import { BrowserRouter, Routes, Route } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import ProtectedRoute from './routes/ProtectedRoute';
import AppLayout from './components/AppLayout';
import Login from './pages/Login';
import Signup from './pages/Signup';
import Overview from './pages/Overview';
import Projects from './pages/Projects';
import { DatasetsList, DatasetDetail } from './pages/Datasets';
import Imports from './pages/Imports';
import ConnectorManager from './pages/ConnectorManager';
import MatchingRuleBuilder from './pages/MatchingRuleBuilder';
import ReviewQueue from './pages/ReviewQueue';
import Users from './pages/Users';
import License from './pages/License';
import AuditLog from './pages/AuditLog';

export default function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <Routes>
          <Route path="/login" element={<Login />} />
          <Route path="/signup" element={<Signup />} />

          <Route element={<ProtectedRoute />}>
            <Route element={<AppLayout />}>
              <Route path="/" element={<Overview />} />
              <Route path="/projects" element={<Projects />} />
              <Route path="/datasets" element={<DatasetsList />} />
              <Route path="/datasets/:datasetId" element={<DatasetDetail />} />
              <Route path="/datasets/:datasetId/matching" element={<MatchingRuleBuilder />} />
              <Route path="/matching-jobs/:jobId/review" element={<ReviewQueue />} />
              <Route path="/connectors" element={<ConnectorManager />} />
              <Route path="/imports" element={<Imports />} />

              <Route element={<ProtectedRoute requireAnyRole={['ADMIN', 'DATA_MANAGER']} />}>
                <Route path="/users" element={<Users />} />
              </Route>

              <Route element={<ProtectedRoute requireAnyRole={['ADMIN']} />}>
                <Route path="/license" element={<License />} />
                <Route path="/audit-log" element={<AuditLog />} />
              </Route>
            </Route>
          </Route>
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  );
}
