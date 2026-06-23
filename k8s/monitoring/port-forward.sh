#!/usr/bin/env bash
# Single read-only bridge: host:9090 -> in-cluster Prometheus.
# Serves both chaos-api (localhost:9090) and Grafana (host.docker.internal:9090).
set -u
while true; do
  kubectl port-forward -n monitoring svc/prometheus 9090:9090
  echo "[$(date +%T)] prometheus port-forward dropped, reconnecting..." >&2
  sleep 1
done