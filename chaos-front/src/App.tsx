import { Layout, Menu } from 'antd';
import { ExperimentOutlined, CloudServerOutlined, LineChartOutlined } from '@ant-design/icons';
import { Routes, Route, Link, useLocation, Navigate } from 'react-router-dom';
import DeploymentsPage from './pages/DeploymentsPage';
import ExperimentsPage from './pages/ExperimentsPage';
import MetricsPage from './pages/MetricsPage';

const { Header, Sider, Content } = Layout;

const MENU = [
  { key: '/deployments', icon: <CloudServerOutlined />, label: <Link to="/deployments">Деплойменты</Link> },
  { key: '/experiments', icon: <ExperimentOutlined />, label: <Link to="/experiments">Эксперименты</Link> },
  { key: '/metrics', icon: <LineChartOutlined />, label: <Link to="/metrics">Метрики</Link> },
];

export default function App() {
  const location = useLocation();
  const selected = MENU.find((m) => location.pathname.startsWith(m.key))?.key ?? '/deployments';

  return (
    <Layout style={{ minHeight: '100vh' }}>
      <Header style={{ display: 'flex', alignItems: 'center', background: '#1f1f1f' }}>
        <div style={{ color: '#fff', fontSize: 18, fontWeight: 600, letterSpacing: 0.5 }}>
          Chaos Platform
        </div>
        <div style={{ color: '#888', marginLeft: 12, fontSize: 13 }}>
          платформа хаос-инжиниринга
        </div>
      </Header>
      <Layout>
        <Sider width={220} style={{ background: '#fff' }}>
          <Menu mode="inline" selectedKeys={[selected]} items={MENU} style={{ height: '100%', borderRight: 0 }} />
        </Sider>
        <Content style={{ padding: 24, background: '#f5f5f5' }}>
          <Routes>
            <Route path="/" element={<Navigate to="/deployments" replace />} />
            <Route path="/deployments" element={<DeploymentsPage />} />
            <Route path="/experiments" element={<ExperimentsPage />} />
            <Route path="/metrics" element={<MetricsPage />} />
            <Route path="/metrics/:deploymentId" element={<MetricsPage />} />
            <Route path="*" element={<Navigate to="/deployments" replace />} />
          </Routes>
        </Content>
      </Layout>
    </Layout>
  );
}
