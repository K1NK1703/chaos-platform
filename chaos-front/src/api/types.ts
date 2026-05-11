import type { components as DeploymentsComponents } from './generated/deployments';
import type { components as ExperimentsComponents } from './generated/experiments';
import type { components as MetricsComponents } from './generated/metrics';

export type DeploymentStatus = DeploymentsComponents['schemas']['DeploymentStatus'];
export type DeploymentResponse = DeploymentsComponents['schemas']['DeploymentResponse'];
export type DeploymentListResponse = DeploymentsComponents['schemas']['DeploymentListResponse'];
export type PodInfo = DeploymentsComponents['schemas']['PodInfo'];

export type ExperimentType = ExperimentsComponents['schemas']['ExperimentType'];
export type ExperimentStatus = ExperimentsComponents['schemas']['ExperimentStatus'];
export type ExperimentRequest = ExperimentsComponents['schemas']['ExperimentRequest'];
export type ExperimentResponse = ExperimentsComponents['schemas']['ExperimentResponse'];

export type MetricsResponse = MetricsComponents['schemas']['MetricsResponse'];
export type ExperimentMetricsItem = MetricsComponents['schemas']['ExperimentMetricsItem'];

export type ApiError = DeploymentsComponents['schemas']['ErrorResponse'];

export interface DeployComposePayload {
  file: File;
  healthCheckPath?: string;
  healthCheckPort?: number;
  metricsPath?: string;
}
