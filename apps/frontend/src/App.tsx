import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './contexts/AuthContext';
import { SidebarProvider } from './contexts/SidebarContext';
import ProtectedRoute from './components/Auth/ProtectedRoute';
import Layout from './components/Layout';
import Placeholder from './pages/Placeholder';
import PublicBooking from './pages/PublicBooking';

function OwnerPanel() {
  return (
    <ProtectedRoute>
      <SidebarProvider>
        <Layout>
          <Routes>
            <Route path="/" element={<Placeholder title="Calendar" icon="calendar_month" description="Day, week and month view of your appointments." />} />
            <Route path="/appointments" element={<Placeholder title="Appointments" icon="event_available" description="Upcoming and past bookings." />} />
            <Route path="/services" element={<Placeholder title="Services" icon="content_cut" description="What you offer: duration, price and deposit." />} />
            <Route path="/availability" element={<Placeholder title="Availability" icon="schedule" description="Working hours, breaks and blocked days." />} />
            <Route path="/clients" element={<Placeholder title="Clients" icon="group" description="Your clients and their booking history." />} />
            <Route path="/settings" element={<Placeholder title="Settings" icon="settings" description="Business details, booking rules and your booking link." />} />
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </Layout>
      </SidebarProvider>
    </ProtectedRoute>
  );
}

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          <Route path="/book" element={<PublicBooking />} />
          <Route path="/*" element={<OwnerPanel />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}
