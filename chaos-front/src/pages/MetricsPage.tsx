import { useCallback, useEffect, useMemo, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import {
  Alert, App, Badge, Button, Card, Col, Empty, Row, Select, Space, Statistic, Switch, Table, Tag, Typography,
} from 'antd';
import { ReloadOutlined } from '@ant-design/icons';
import {
  CartesianGrid, Line, LineChart, ResponsiveContainer, Tooltip as RTooltip, XAxis, YAxis, Legend,
} from 'recharts';
import dayjs from 'dayjs';
import { deploymentsApi } from '../api/deployments';
import { experimentsApi } from '../api/experiments';
import { metricsApi } from '../api/metrics';
import type { DeploymentListResponse, ExperimentMetricsItem, ExperimentResponse } from '../api/types';
import { ChaosApiError } from '../api/client';
import { formatDateTime, formatPercent, formatSeconds } from '../utils/format';
import { usePolling } from '../hooks/usePolling';

const POLL_INTERVAL_MS = 10_000;

const { Title, Text } = Typography;

export default function MetricsPage() {
  const { message } = App.useApp();
  const { deploymentId: routeId } = useParams();
  const navigate = useNavigate();
  const [deployments, setDeployments] = useState<DeploymentListResponse[]>([]);
  const [items, setItems] = useState<ExperimentMetricsItem[]>([]);
  const [experiments, setExperiments] = useState<ExperimentResponse[]>([]);
  const [loading, setLoading] = useState(false);
  const [selected, setSelected] = useState<string | undefined>(routeId);
  const [autoRefresh, setAutoRefresh] = useState(true);

  useEffect(() => {
    deploymentsApi.list().then(setDeployments).catch(() => undefined);
  }, []);

  useEffect(() => {
    setSelected(routeId);
  }, [routeId]);

  const reload = useCallback(async (silent = false) => {
    if (!selected) {
      setItems([]);
      setExperiments([]);
      return;
    }
    if (!silent) setLoading(true);
    try {
      const [metricsResp, experimentsResp] = await Promise.all([
        metricsApi.getByDeployment(selected),
        experimentsApi.list(selected),
      ]);
      const sorted = [...(metricsResp.items ?? [])].sort(
        (a, b) => (a.startedAt ?? '').localeCompare(b.startedAt ?? ''),
      );
      setItems(sorted);
      setExperiments(experimentsResp);
    } catch (err) {
      if (!silent) {
        message.error(err instanceof ChaosApiError ? err.message : 'Не удалось загрузить метрики');
        setItems([]);
      }
    } finally {
      if (!silent) setLoading(false);
    }
  }, [selected, message]);

  useEffect(() => {
    reload();
  }, [reload]);

  usePolling(() => reload(true), POLL_INTERVAL_MS, !!selected && autoRefresh);

  const onSelect = (value?: string) => {
    setSelected(value);
    if (value) navigate(`/metrics/${value}`, { replace: true });
    else navigate('/metrics', { replace: true });
  };

  const pendingMetrics = useMemo(() => {
    if (!selected) return { runningCount: 0, completedAwaitingMetrics: 0 };
    const metricIds = new Set(items.map((x) => x.experimentId));
    const running = experiments.filter((e) => e.status === 'PENDING' || e.status === 'RUNNING').length;
    const awaiting = experiments
      .filter((e) => e.status === 'COMPLETED' && e.experimentId && !metricIds.has(e.experimentId))
      .length;
    return { runningCount: running, completedAwaitingMetrics: awaiting };
  }, [experiments, items, selected]);

  const aggregates = useMemo(() => {
    if (items.length === 0) return null;
    const avg = (vals: (number | undefined)[]) => {
      const xs = vals.filter((v): v is number => v != null);
      if (xs.length === 0) return undefined;
      return xs.reduce((a, b) => a + b, 0) / xs.length;
    };
    return {
      count: items.length,
      avgUptime: avg(items.map((x) => x.uptime)),
      avgMttr: avg(items.map((x) => x.mttrSeconds)),
      avgMtbf: avg(items.map((x) => x.mtbfSeconds)),
      avgErrorRate: avg(items.map((x) => x.errorRate ?? undefined)),
    };
  }, [items]);

  const chartData = useMemo(
    () => items.map((x) => ({
      time: dayjs(x.startedAt).format('DD.MM HH:mm'),
      type: x.experimentType,
      uptime: x.uptime != null ? Number((x.uptime * 100).toFixed(2)) : null,
      mttr: x.mttrSeconds != null ? Number(x.mttrSeconds.toFixed(2)) : null,
      mtbf: x.mtbfSeconds != null ? Number(x.mtbfSeconds.toFixed(2)) : null,
    })),
    [items],
  );

  const columns = [
    {
      title: 'Эксперимент',
      dataIndex: 'experimentId',
      key: 'experimentId',
      width: 130,
      render: (id?: string) => <Text code copyable={{ text: id }}>{id?.slice(0, 8)}…</Text>,
    },
    {
      title: 'Тип',
      dataIndex: 'experimentType',
      key: 'experimentType',
      width: 150,
      render: (v?: string) => <Tag color="purple">{v}</Tag>,
    },
    {
      title: 'Запущен',
      dataIndex: 'startedAt',
      key: 'startedAt',
      width: 170,
      render: (v?: string) => <Text type="secondary" style={{ fontSize: 12 }}>{formatDateTime(v)}</Text>,
    },
    {
      title: 'Uptime',
      dataIndex: 'uptime',
      key: 'uptime',
      width: 100,
      render: (v?: number) => {
        const txt = formatPercent(v);
        const color = v == null ? undefined : v >= 0.99 ? 'green' : v >= 0.9 ? 'orange' : 'red';
        return <Tag color={color}>{txt}</Tag>;
      },
    },
    {
      title: 'MTTR',
      dataIndex: 'mttrSeconds',
      key: 'mttrSeconds',
      width: 100,
      render: (v?: number) => formatSeconds(v),
    },
    {
      title: 'MTBF',
      dataIndex: 'mtbfSeconds',
      key: 'mtbfSeconds',
      width: 100,
      render: (v?: number) => formatSeconds(v),
    },
    {
      title: 'Error rate',
      dataIndex: 'errorRate',
      key: 'errorRate',
      width: 110,
      render: (v?: number | null) => v == null ? <Text type="secondary">—</Text> : formatPercent(v),
    },
  ];

  return (
    <div>
      <div style={{ display: 'flex', alignItems: 'center', marginBottom: 16 }}>
        <Title level={3} style={{ margin: 0 }}>Метрики надёжности</Title>
        <div style={{ flex: 1 }} />
        <Space>
          <Select
            allowClear
            placeholder="Выберите деплоймент"
            style={{ width: 320 }}
            value={selected}
            onChange={onSelect}
            options={deployments.map((d) => ({
              value: d.deploymentId!,
              label: `${d.namespaceName ?? d.deploymentId} (${d.status ?? '—'})`,
            }))}
          />
          <Space size={4}>
            <Switch
              size="small"
              checked={autoRefresh}
              onChange={setAutoRefresh}
              disabled={!selected}
            />
            <Text type="secondary" style={{ fontSize: 12 }}>авто-обновление {POLL_INTERVAL_MS / 1000}с</Text>
          </Space>
          <Button icon={<ReloadOutlined />} onClick={() => reload(false)} disabled={!selected}>Обновить</Button>
        </Space>
      </div>

      {!selected && (
        <Card>
          <Empty description="Выберите деплоймент, чтобы увидеть историю метрик" />
        </Card>
      )}

      {selected && (pendingMetrics.runningCount > 0 || pendingMetrics.completedAwaitingMetrics > 0) && (
        <Alert
          type="info"
          showIcon
          style={{ marginBottom: 16 }}
          message={
            <Space>
              <Badge status="processing" />
              {pendingMetrics.runningCount > 0 && (
                <span>Выполняется экспериментов: <b>{pendingMetrics.runningCount}</b>.</span>
              )}
              {pendingMetrics.completedAwaitingMetrics > 0 && (
                <span>Ожидают сбора метрик: <b>{pendingMetrics.completedAwaitingMetrics}</b> (≈30–60с после завершения).</span>
              )}
            </Space>
          }
          description={
            autoRefresh
              ? <Text type="secondary" style={{ fontSize: 12 }}>Страница обновляется автоматически каждые {POLL_INTERVAL_MS / 1000}с.</Text>
              : <Text type="secondary" style={{ fontSize: 12 }}>Авто-обновление выключено. Включите переключатель или нажмите «Обновить».</Text>
          }
        />
      )}

      {selected && aggregates && (
        <Row gutter={16} style={{ marginBottom: 16 }}>
          <Col span={6}>
            <Card>
              <Statistic title="Экспериментов" value={aggregates.count} />
            </Card>
          </Col>
          <Col span={6}>
            <Card>
              <Statistic
                title="Средний uptime"
                value={aggregates.avgUptime != null ? aggregates.avgUptime * 100 : undefined}
                precision={2}
                suffix="%"
              />
            </Card>
          </Col>
          <Col span={6}>
            <Card>
              <Statistic
                title="Средний MTTR"
                value={aggregates.avgMttr ?? undefined}
                precision={1}
                suffix="с"
              />
            </Card>
          </Col>
          <Col span={6}>
            <Card>
              <Statistic
                title="Средний MTBF"
                value={aggregates.avgMtbf ?? undefined}
                precision={1}
                suffix="с"
              />
            </Card>
          </Col>
        </Row>
      )}

      {selected && chartData.length > 0 && (
        <Card title="История по экспериментам" style={{ marginBottom: 16 }}>
          <ResponsiveContainer width="100%" height={280}>
            <LineChart data={chartData} margin={{ top: 8, right: 24, left: 0, bottom: 0 }}>
              <CartesianGrid strokeDasharray="3 3" />
              <XAxis dataKey="time" tick={{ fontSize: 11 }} />
              <YAxis yAxisId="left" tick={{ fontSize: 11 }} domain={[0, 100]} unit="%" />
              <YAxis yAxisId="right" orientation="right" tick={{ fontSize: 11 }} unit="с" />
              <RTooltip />
              <Legend />
              <Line yAxisId="left" type="monotone" dataKey="uptime" name="Uptime, %" stroke="#52c41a" />
              <Line yAxisId="right" type="monotone" dataKey="mttr" name="MTTR, с" stroke="#fa541c" />
              <Line yAxisId="right" type="monotone" dataKey="mtbf" name="MTBF, с" stroke="#1677ff" />
            </LineChart>
          </ResponsiveContainer>
        </Card>
      )}

      {selected && (
        <Card title="Детально по экспериментам">
          <Table
            rowKey={(r) => r.experimentId ?? Math.random().toString()}
            columns={columns}
            dataSource={items}
            loading={loading}
            pagination={{ pageSize: 20, showSizeChanger: false }}
            size="middle"
          />
        </Card>
      )}
    </div>
  );
}
