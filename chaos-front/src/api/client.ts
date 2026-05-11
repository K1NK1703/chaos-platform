import axios, { AxiosError } from 'axios';
import type { ApiError } from './types';

export const http = axios.create({
  baseURL: '',
  timeout: 30_000,
});

export class ChaosApiError extends Error {
  readonly errorCode?: string;
  readonly status?: number;

  constructor(message: string, status?: number, errorCode?: string) {
    super(message);
    this.errorCode = errorCode;
    this.status = status;
  }
}

http.interceptors.response.use(
  (resp) => resp,
  (error: AxiosError<ApiError>) => {
    const data = error.response?.data;
    const message = data?.message ?? error.message ?? 'Network error';
    return Promise.reject(new ChaosApiError(message, error.response?.status, data?.errorCode));
  },
);
