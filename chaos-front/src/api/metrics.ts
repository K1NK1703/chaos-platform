import { http } from './client';
import type { MetricsResponse } from './types';

const BASE = '/api/v1/chaos/metrics';

export const metricsApi = {
  getByDeployment: async (deploymentId: string): Promise<MetricsResponse> => {
    const { data } = await http.get<MetricsResponse>(`${BASE}/${deploymentId}`);
    return data;
  },
};
