import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  Alert, App, Badge, Button, Card, Form, Input, InputNumber, Modal, Select, Space, Switch, Table, Tooltip, Typography,
} from 'antd';
import { PlusOutlined, ReloadOutlined } from '@ant-design/icons';
import { usePolling } from '../hooks/usePolling';

const POLL_INTERVAL_MS = 5_000;
import { deploymentsApi } from '../api/deployments';
import { experimentsApi } from '../api/experiments';
import type {
  DeploymentListResponse, ExperimentRequest, ExperimentResponse, ExperimentType, PodInfo,
} from '../api/types';
import { ChaosApiError } from '../api/client';
import StatusTag from '../components/StatusTag';
import { formatDateTime, formatDuration } from '../utils/format';

const { Title, Text } = Typography;

const TYPE_OPTIONS: { value: ExperimentType; label: string; hint: string }[] = [
  { value: 'POD_KILL', label: 'POD_KILL', hint: 'Убивает один под (target — имя пода)' },
  { value: 'NETWORK_DELAY', label: 'NETWORK_DELAY', hint: 'NetworkPolicy блокирует сетевой трафик' },
  { value: 'RESOURCE_STRESS', label: 'RESOURCE_STRESS', hint: 'Stress-нагрузка на CPU/RAM (нужны cpuLoad / memoryLoad)' },
];

interface FormValues {
  deploymentId: string;
  type: ExperimentType;
  targetPod?: string;
  durationSeconds: number;
  cpuLoad?: string;
  memoryLoad?: string;
}

export default function ExperimentsPage() {
  const { message } = App.useApp();
  const [deployments, setDeployments] = useState<DeploymentListResponse[]>([]);
  const [items, setItems] = useState<ExperimentResponse[]>([]);
  const [loading, setLoading] = useState(false);
  const [filterDeploymentId, setFilterDeploymentId] = useState<string | undefined>();
  const [autoRefresh, setAutoRefresh] = useState(true);
  const [modalOpen, setModalOpen] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [form] = Form.useForm<FormValues>();
  const watchedType = Form.useWatch('type', form);
  const watchedDeploymentId = Form.useWatch('deploymentId', form);
  const [pods, setPods] = useState<PodInfo[]>([]);
  const [podsLoading, setPodsLoading] = useState(false);

  const reloadDeployments = useCallback(async () => {
    try {
      setDeployments(await deploymentsApi.list());
    } catch {
      // ignore — secondary lookup
    }
  }, []);

  const reload = useCallback(async (silent = false) => {
    if (!silent) setLoading(true);
    try {
      setItems(await experimentsApi.list(filterDeploymentId));
    } catch (err) {
      if (!silent) message.error(err instanceof ChaosApiError ? err.message : 'Не удалось загрузить эксперименты');
    } finally {
      if (!silent) setLoading(false);
    }
  }, [filterDeploymentId, message]);

  const hasInFlight = useMemo(
    () => items.some((x) => x.status === 'PENDING' || x.status === 'RUNNING'),
    [items],
  );

  useEffect(() => {
    reloadDeployments();
  }, [reloadDeployments]);

  useEffect(() => {
    reload();
  }, [reload]);

  // Тикаем только пока есть незавершённые эксперименты — иначе нет смысла грузить сервер.
  usePolling(() => reload(true), POLL_INTERVAL_MS, autoRefresh && hasInFlight);

  useEffect(() => {
    if (watchedType !== 'POD_KILL' || !watchedDeploymentId) {
      setPods([]);
      return;
    }
    let cancelled = false;
    setPodsLoading(true);
    deploymentsApi.listPods(watchedDeploymentId)
      .then((list) => { if (!cancelled) setPods(list); })
      .catch(() => { if (!cancelled) setPods([]); })
      .finally(() => { if (!cancelled) setPodsLoading(false); });
    return () => { cancelled = true; };
  }, [watchedType, watchedDeploymentId]);

  const deploymentOptions = useMemo(
    () => deployments.map((d) => ({
      value: d.deploymentId!,
      label: `${d.namespaceName ?? d.deploymentId} (${d.status ?? '—'})`,
      disabled: d.status !== 'RUNNING',
    })),
    [deployments],
  );

  const onSubmit = async () => {
    const values = await form.validateFields();
    const request: ExperimentRequest = {
      deploymentId: values.deploymentId,
      type: values.type,
      durationSeconds: values.durationSeconds,
    };
    if (values.targetPod) request.targetPod = values.targetPod;
    if (values.cpuLoad) request.cpuLoad = values.cpuLoad;
    if (values.memoryLoad) request.memoryLoad = values.memoryLoad;

    setSubmitting(true);
    try {
      const resp = await experimentsApi.submit(request);
      message.success(`Эксперимент запущен: ${resp.experimentId?.slice(0, 8)}…`);
      setModalOpen(false);
      form.resetFields();
      reload();
    } catch (err) {
      message.error(err instanceof ChaosApiError ? err.message : 'Ошибка запуска эксперимента');
    } finally {
      setSubmitting(false);
    }
  };

  const columns = [
    {
      title: 'ID',
      dataIndex: 'experimentId',
      key: 'experimentId',
      width: 130,
      render: (id?: string) => <Text code copyable={{ text: id }}>{id?.slice(0, 8)}…</Text>,
    },
    {
      title: 'Тип',
      dataIndex: 'type',
      key: 'type',
      width: 150,
      render: (v?: string) => <Text strong>{v}</Text>,
    },
    {
      title: 'Деплоймент',
      dataIndex: 'deploymentId',
      key: 'deploymentId',
      render: (id?: string) => {
        const d = deployments.find((x) => x.deploymentId === id);
        return <Text type="secondary" style={{ fontSize: 12 }}>{d?.namespaceName ?? id?.slice(0, 8)}</Text>;
      },
    },
    {
      title: 'Статус',
      dataIndex: 'status',
      key: 'status',
      width: 120,
      render: (v?: string) => <StatusTag kind="experiment" value={v} />,
    },
    {
      title: 'Длительность',
      key: 'duration',
      width: 110,
      render: (_: unknown, r: ExperimentResponse) => (
        <Text type="secondary" style={{ fontSize: 12 }}>
          {formatDuration(r.startedAt, r.finishedAt)}
        </Text>
      ),
    },
    {
      title: 'Запущен',
      dataIndex: 'startedAt',
      key: 'startedAt',
      width: 170,
      render: (v?: string) => <Text type="secondary" style={{ fontSize: 12 }}>{formatDateTime(v)}</Text>,
    },
    {
      title: 'Результат',
      dataIndex: 'result',
      key: 'result',
      render: (v?: string) =>
        v ? <Tooltip title={v}><Text style={{ fontSize: 12 }} ellipsis>{v}</Text></Tooltip> : <Text type="secondary">—</Text>,
    },
  ];

  const typeHint = TYPE_OPTIONS.find((t) => t.value === watchedType)?.hint;

  return (
    <div>
      <div style={{ display: 'flex', alignItems: 'center', marginBottom: 16 }}>
        <Title level={3} style={{ margin: 0 }}>Эксперименты</Title>
        <div style={{ flex: 1 }} />
        <Space>
          <Select
            allowClear
            placeholder="Все деплойменты"
            style={{ width: 280 }}
            value={filterDeploymentId}
            onChange={setFilterDeploymentId}
            options={deployments.map((d) => ({
              value: d.deploymentId!,
              label: d.namespaceName ?? d.deploymentId,
            }))}
          />
          <Space size={4}>
            <Switch size="small" checked={autoRefresh} onChange={setAutoRefresh} />
            <Text type="secondary" style={{ fontSize: 12 }}>авто {POLL_INTERVAL_MS / 1000}с</Text>
            {autoRefresh && hasInFlight && <Badge status="processing" text={<Text type="secondary" style={{ fontSize: 12 }}>идёт</Text>} />}
          </Space>
          <Button icon={<ReloadOutlined />} onClick={() => reload(false)}>Обновить</Button>
          <Button type="primary" icon={<PlusOutlined />} onClick={() => setModalOpen(true)}>
            Запустить
          </Button>
        </Space>
      </div>

      <Card>
        <Table
          rowKey={(r) => r.experimentId ?? Math.random().toString()}
          columns={columns}
          dataSource={items}
          loading={loading}
          pagination={{ pageSize: 10, showSizeChanger: false }}
          size="middle"
        />
      </Card>

      <Modal
        title="Запуск хаос-эксперимента"
        open={modalOpen}
        onCancel={() => setModalOpen(false)}
        onOk={onSubmit}
        confirmLoading={submitting}
        okText="Запустить"
        cancelText="Отмена"
        width={640}
        destroyOnClose
      >
        <Form
          form={form}
          layout="vertical"
          initialValues={{ durationSeconds: 30, type: 'POD_KILL' as ExperimentType }}
        >
          <Form.Item
            name="deploymentId"
            label="Деплоймент"
            rules={[{ required: true, message: 'Выберите деплоймент' }]}
          >
            <Select
              placeholder="Выберите деплоймент"
              options={deploymentOptions}
              showSearch
              optionFilterProp="label"
            />
          </Form.Item>

          <Form.Item
            name="type"
            label="Тип эксперимента"
            rules={[{ required: true }]}
          >
            <Select options={TYPE_OPTIONS.map((t) => ({ value: t.value, label: t.label }))} />
          </Form.Item>

          {typeHint && <Alert type="info" message={typeHint} style={{ marginBottom: 12 }} />}

          <Form.Item
            name="durationSeconds"
            label="Длительность, сек"
            rules={[{ required: true }, { type: 'number', min: 1, max: 600 }]}
          >
            <InputNumber min={1} max={600} style={{ width: '100%' }} />
          </Form.Item>

          {watchedType === 'POD_KILL' && (
            <Form.Item
              name="targetPod"
              label="Целевой под (необязательно)"
              tooltip="Имя пода. Если пусто — бэкенд возьмёт первый из namespace"
            >
              <Select
                allowClear
                showSearch
                loading={podsLoading}
                placeholder={watchedDeploymentId ? 'Выберите под или оставьте пусто' : 'Сначала выберите деплоймент'}
                disabled={!watchedDeploymentId}
                optionFilterProp="label"
                notFoundContent={podsLoading ? 'Загрузка…' : 'Нет подов в namespace'}
                options={pods.map((p) => {
                  const label = p.name ?? '—';
                  const ready = p.ready ? 'Ready' : 'NotReady';
                  const phase = p.phase ?? '—';
                  const restarts = p.restartCount ?? 0;
                  return {
                    value: p.name!,
                    label,
                    title: `${label} · ${phase} · ${ready} · restarts=${restarts}`,
                  };
                })}
                optionRender={(opt) => {
                  const p = pods.find((x) => x.name === opt.value);
                  if (!p) return <span>{opt.label}</span>;
                  return (
                    <Space size={8}>
                      <Text>{p.name}</Text>
                      <Text type="secondary" style={{ fontSize: 12 }}>{p.phase}</Text>
                      <Badge status={p.ready ? 'success' : 'warning'} text={<Text style={{ fontSize: 12 }}>{p.ready ? 'Ready' : 'NotReady'}</Text>} />
                      {(p.restartCount ?? 0) > 0 && (
                        <Text type="secondary" style={{ fontSize: 12 }}>restarts={p.restartCount}</Text>
                      )}
                    </Space>
                  );
                }}
              />
            </Form.Item>
          )}

          {watchedType === 'RESOURCE_STRESS' && (
            <>
              <Form.Item name="cpuLoad" label="CPU load" tooltip="Например '500m' или '2'">
                <Input placeholder="500m" />
              </Form.Item>
              <Form.Item name="memoryLoad" label="Memory load" tooltip="Например '256Mi' или '1Gi'">
                <Input placeholder="256Mi" />
              </Form.Item>
            </>
          )}
        </Form>
      </Modal>
    </div>
  );
}
