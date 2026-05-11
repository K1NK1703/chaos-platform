import { useEffect, useRef } from 'react';

/**
 * Запускает callback каждые intervalMs пока enabled === true.
 * Не вызывает callback на mount — только по таймеру (первичная загрузка делается отдельно).
 * Корректно перезапускается при изменении интервала или флага.
 */
export function usePolling(callback: () => void | Promise<void>, intervalMs: number, enabled: boolean) {
  const cbRef = useRef(callback);
  cbRef.current = callback;

  useEffect(() => {
    if (!enabled) return;
    const id = window.setInterval(() => {
      void cbRef.current();
    }, intervalMs);
    return () => window.clearInterval(id);
  }, [intervalMs, enabled]);
}
