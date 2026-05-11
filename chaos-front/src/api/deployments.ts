import { http } from './client';
import type {
  DeployComposePayload,
  DeploymentListResponse,
  DeploymentResponse,
  PodInfo,
} from './types';

const BASE = '/api/v1/chaos/deployments';

export const deploymentsApi = {
  list: async (): Promise<DeploymentListResponse[]> => {
    const { data } = await http.get<DeploymentListResponse[]>(BASE);
    return data;
  },

  getById: async (id: string): Promise<DeploymentListResponse> => {
    const { data } = await http.get<DeploymentListResponse>(`${BASE}/${id}`);
    return data;
  },

  deploy: async (payload: DeployComposePayload): Promise<DeploymentResponse> => {
    const form = new FormData();
    form.append('file', payload.file);
    if (payload.healthCheckPath) form.append('healthCheckPath', payload.healthCheckPath);
    if (payload.healthCheckPort != null) form.append('healthCheckPort', String(payload.healthCheckPort));
    if (payload.metricsPath) form.append('metricsPath', payload.metricsPath);
    const { data } = await http.post<DeploymentResponse>(BASE, form);
    return data;
  },

  delete: async (id: string): Promise<void> => {
    await http.delete(`${BASE}/${id}`);
  },

  listPods: async (id: string): Promise<PodInfo[]> => {
    const { data } = await http.get<PodInfo[]>(`${BASE}/${id}/pods`);
    return data;
  },
};
