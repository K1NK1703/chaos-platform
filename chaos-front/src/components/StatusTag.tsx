import { Tag } from 'antd';
import type { DeploymentStatus, ExperimentStatus } from '../api/types';

const DEPLOYMENT_COLORS: Record<DeploymentStatus, string> = {
  RUNNING: 'green',
  DELETING: 'orange',
  DELETED: 'default',
  FAILED: 'red',
};

const EXPERIMENT_COLORS: Record<ExperimentStatus, string> = {
  PENDING: 'default',
  RUNNING: 'processing',
  COMPLETED: 'green',
  FAILED: 'red',
};

interface Props {
  kind: 'deployment' | 'experiment';
  value?: string;
}

export default function StatusTag({ kind, value }: Props) {
  if (!value) return <Tag>—</Tag>;
  const color = kind === 'deployment'
    ? DEPLOYMENT_COLORS[value as DeploymentStatus]
    : EXPERIMENT_COLORS[value as ExperimentStatus];
  return <Tag color={color ?? 'default'}>{value}</Tag>;
}
