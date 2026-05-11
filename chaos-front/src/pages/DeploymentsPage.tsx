import { useCallback, useEffect, useState } from 'react';
import {
  Button, Card, Form, Input, InputNumber, Modal, Popconfirm, Space, Table, Typography, Upload, App,
} from 'antd';
import type { UploadFile } from 'antd';
import { DeleteOutlined, InboxOutlined, LineChartOutlined, PlusOutlined, ReloadOutlined } from '@ant-design/icons';
import { Link } from 'react-router-dom';
import { deploymentsApi } from '../api/deployments';
import type { DeploymentListResponse } from '../api/types';
import { ChaosApiError } from '../api/client';
import StatusTag from '../components/StatusTag';
import { formatDateTime } from '../utils/format';

const { Title, Text } = Typography;
const { Dragger } = Upload;

interface DeployFormValues {
  healthCheckPath?: string;
  healthCheckPort?: number;
  metricsPath?: string;
}

export default function DeploymentsPage() {
  const { message } = App.useApp();
  const [items, setItems] = useState<DeploymentListResponse[]>([]);
  const [loading, setLoading] = useState(false);
  const [modalOpen, setModalOpen] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [fileList, setFileList] = useState<UploadFile[]>([]);
  const [form] = Form.useForm<DeployFormValues>();

  const reload = useCallback(async () => {
    setLoading(true);
    try {
      const data = await deploymentsApi.list();
      setItems(data);
    } catch (err) {
      message.error(err instanceof ChaosApiError ? err.message : 'Не удалось загрузить деплойменты');
    } finally {
      setLoading(false);
    }
  }, [message]);

  useEffect(() => {
    reload();
  }, [reload]);

  const onSubmit = async () => {
    const values = await form.validateFields();
    if (fileList.length === 0) {
      message.warning('Выберите docker-compose файл');
      return;
    }
    const file = fileList[0].originFileObj;
    if (!file) {
      message.warning('Файл не прочитан');
      return;
    }
    setSubmitting(true);
    try {
      const resp = await deploymentsApi.deploy({
        file,
        healthCheckPath: values.healthCheckPath || undefined,
        healthCheckPort: values.healthCheckPort,
        metricsPath: values.metricsPath || undefined,
      });
      message.success(`Деплой принят: ${resp.namespaceName ?? resp.deploymentId}`);
      setModalOpen(false);
      form.resetFields();
      setFileList([]);
      reload();
    } catch (err) {
      message.error(err instanceof ChaosApiError ? err.message : 'Ошибка деплоя');
    } finally {
      setSubmitting(false);
    }
  };

  const onDelete = async (id: string) => {
    try {
      await deploymentsApi.delete(id);
      message.success('Деплоймент удалён');
      reload();
    } catch (err) {
      message.error(err instanceof ChaosApiError ? err.message : 'Не удалось удалить');
    }
  };

  const columns = [
    {
      title: 'ID',
      dataIndex: 'deploymentId',
      key: 'deploymentId',
      width: 280,
      render: (id?: string) => <Text code copyable={{ text: id }}>{id?.slice(0, 8)}…</Text>,
    },
    {
      title: 'Namespace',
      dataIndex: 'namespaceName',
      key: 'namespaceName',
      render: (v?: string) => <Text strong>{v ?? '—'}</Text>,
    },
    {
      title: 'Статус',
      dataIndex: 'status',
      key: 'status',
      width: 120,
      render: (v?: string) => <StatusTag kind="deployment" value={v} />,
    },
    {
      title: 'Health-check',
      key: 'healthCheck',
      render: (_: unknown, r: DeploymentListResponse) => (
        <Text type="secondary" style={{ fontSize: 12 }}>
          {r.healthCheckPath ?? '/'}{r.healthCheckPort ? `:${r.healthCheckPort}` : ''}
        </Text>
      ),
    },
    {
      title: 'Metrics path',
      dataIndex: 'metricsPath',
      key: 'metricsPath',
      render: (v?: string) => v ? <Text code>{v}</Text> : <Text type="secondary">—</Text>,
    },
    {
      title: 'Создан',
      dataIndex: 'createdAt',
      key: 'createdAt',
      width: 170,
      render: (v?: string) => <Text type="secondary" style={{ fontSize: 12 }}>{formatDateTime(v)}</Text>,
    },
    {
      title: 'Действия',
      key: 'actions',
      width: 200,
      render: (_: unknown, r: DeploymentListResponse) => (
        <Space>
          <Link to={`/metrics/${r.deploymentId}`}>
            <Button size="small" icon={<LineChartOutlined />}>Метрики</Button>
          </Link>
          <Popconfirm
            title="Удалить деплоймент?"
            description="Будет удалён namespace со всеми ресурсами"
            okText="Удалить"
            okButtonProps={{ danger: true }}
            cancelText="Отмена"
            onConfirm={() => r.deploymentId && onDelete(r.deploymentId)}
            disabled={r.status === 'DELETED' || r.status === 'DELETING'}
          >
            <Button
              size="small"
              danger
              icon={<DeleteOutlined />}
              disabled={r.status === 'DELETED' || r.status === 'DELETING'}
            />
          </Popconfirm>
        </Space>
      ),
    },
  ];

  return (
    <div>
      <div style={{ display: 'flex', alignItems: 'center', marginBottom: 16 }}>
        <Title level={3} style={{ margin: 0 }}>Деплойменты</Title>
        <div style={{ flex: 1 }} />
        <Space>
          <Button icon={<ReloadOutlined />} onClick={reload}>Обновить</Button>
          <Button type="primary" icon={<PlusOutlined />} onClick={() => setModalOpen(true)}>
            Новый деплой
          </Button>
        </Space>
      </div>

      <Card>
        <Table
          rowKey={(r) => r.deploymentId ?? Math.random().toString()}
          columns={columns}
          dataSource={items}
          loading={loading}
          pagination={{ pageSize: 10, showSizeChanger: false }}
          size="middle"
        />
      </Card>

      <Modal
        title="Деплой Docker Compose"
        open={modalOpen}
        onCancel={() => setModalOpen(false)}
        onOk={onSubmit}
        confirmLoading={submitting}
        okText="Задеплоить"
        cancelText="Отмена"
        width={640}
        destroyOnClose
      >
        <Form form={form} layout="vertical" initialValues={{ healthCheckPath: '/' }}>
          <Form.Item label="docker-compose файл" required>
            <Dragger
              fileList={fileList}
              beforeUpload={(file) => {
                setFileList([{
                  uid: file.uid ?? '-1',
                  name: file.name,
                  status: 'done',
                  originFileObj: file,
                }]);
                return false;
              }}
              onRemove={() => setFileList([])}
              maxCount={1}
              accept=".yml,.yaml"
            >
              <p className="ant-upload-drag-icon"><InboxOutlined /></p>
              <p className="ant-upload-text">Перетащите файл или кликните</p>
              <p className="ant-upload-hint">.yml или .yaml</p>
            </Dragger>
          </Form.Item>

          <Form.Item
            name="healthCheckPath"
            label="Health-check path"
            tooltip="HTTP-путь для blackbox-пробы. По умолчанию /"
          >
            <Input placeholder="/health" />
          </Form.Item>

          <Form.Item
            name="healthCheckPort"
            label="Health-check port"
            tooltip="Если не указан — берётся основной порт из compose"
          >
            <InputNumber placeholder="8080" min={1} max={65535} style={{ width: '100%' }} />
          </Form.Item>

          <Form.Item
            name="metricsPath"
            label="Metrics path"
            tooltip="Например /actuator/prometheus. Если не указан — внутренние метрики не собираются"
          >
            <Input placeholder="/actuator/prometheus" />
          </Form.Item>
        </Form>
      </Modal>
    </div>
  );
}
