import { http } from './client';
import type { ExperimentRequest, ExperimentResponse } from './types';

const BASE = '/api/v1/chaos/experiments';

export const experimentsApi = {
  list: async (deploymentId?: string): Promise<ExperimentResponse[]> => {
    const { data } = await http.get<ExperimentResponse[]>(BASE, {
      params: deploymentId ? { deploymentId } : undefined,
    });
    return data;
  },

  getById: async (id: string): Promise<ExperimentResponse> => {
    const { data } = await http.get<ExperimentResponse>(`${BASE}/${id}`);
    return data;
  },

  submit: async (request: ExperimentRequest): Promise<ExperimentResponse> => {
    const { data } = await http.post<ExperimentResponse>(BASE, request);
    return data;
  },
};
