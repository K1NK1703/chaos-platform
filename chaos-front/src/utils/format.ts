import dayjs from 'dayjs';

export const formatDateTime = (iso?: string): string => {
  if (!iso) return '—';
  return dayjs(iso).format('DD.MM.YYYY HH:mm:ss');
};

export const formatDuration = (startIso?: string, endIso?: string): string => {
  if (!startIso || !endIso) return '—';
  const seconds = dayjs(endIso).diff(dayjs(startIso), 'second');
  if (seconds < 60) return `${seconds}с`;
  const m = Math.floor(seconds / 60);
  const s = seconds % 60;
  return `${m}м ${s}с`;
};

export const formatPercent = (value?: number): string => {
  if (value == null) return '—';
  return `${(value * 100).toFixed(2)}%`;
};

export const formatSeconds = (value?: number): string => {
  if (value == null) return '—';
  if (value === 0) return '0с';
  return `${value.toFixed(1)}с`;
};
