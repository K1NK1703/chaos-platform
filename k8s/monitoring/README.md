# In-cluster monitoring stack

Prometheus + blackbox-exporter run inside minikube so probes traverse the pod
network (Calico NetworkPolicy applies — required for an honest NETWORK_DELAY
experiment). Prometheus auto-discovers targets via `kubernetes_sd_configs` from
Service annotations stamped by chaos-api at deploy time:

- `prometheus.io/probe: "true"` — blackbox HTTP probe of the Service ClusterIP
- `prometheus.io/probe-path`, `prometheus.io/probe-port`
- `prometheus.io/scrape: "true"`, `prometheus.io/metrics-path` — internal metrics
- `prometheus.io/deployment-id` — relabeled into the `deployment_id` metric label

## Apply

```bash
kubectl apply -f k8s/monitoring/00-namespace.yaml
kubectl apply -f k8s/monitoring/10-prometheus-rbac.yaml
kubectl apply -f k8s/monitoring/20-blackbox.yaml
kubectl apply -f k8s/monitoring/30-prometheus.yaml
kubectl wait --for=condition=Available deploy/blackbox-exporter deploy/prometheus -n monitoring --timeout=120s
```

## Bridge to host (Grafana in docker + chaos-api on host)

```bash
nohup k8s/monitoring/port-forward.sh > /tmp/prom-pf.log 2>&1 &
```

Exposes in-cluster Prometheus at `localhost:9090` (chaos-api) and
`host.docker.internal:9090` (Grafana datasource).

## Teardown

```bash
kubectl delete -f k8s/monitoring/
pkill -f 'port-forward -n monitoring svc/prometheus'
```