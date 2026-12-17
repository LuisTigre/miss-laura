import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './contexts/AuthContext';
import { SidebarProvider } from './contexts/SidebarContext';
import ProtectedRoute from './components/Auth/ProtectedRoute';
import Layout from './components/Layout';
import OwnerGate from './components/Auth/OwnerGate';
import { HeaderActionsProvider } from './contexts/HeaderActionsContext';
import CalendarPage from './pages/owner/CalendarPage';
import AppointmentsPage from './pages/owner/AppointmentsPage';
import ServicesPage from './pages/owner/ServicesPage';
import ServiceImportPage from './pages/owner/ServiceImportPage';
import AvailabilityPage from './pages/owner/AvailabilityPage';
import ClientsPage from './pages/owner/ClientsPage';
import ReviewsPage from './pages/owner/ReviewsPage';
import SettingsPage from './pages/owner/SettingsPage';
import PublicLayout from './components/public/PublicLayout';
import BookingHome from './pages/public/BookingHome';
import ServiceBooking from './pages/public/ServiceBooking';
import CancelBooking from './pages/public/CancelBooking';
import ReviewPage from './pages/public/ReviewPage';

function OwnerPanel() {
  return (
    <ProtectedRoute>
      <OwnerGate>
        <SidebarProvider>
          <HeaderActionsProvider>
            <Layout>
              <Routes>
                <Route path="/" element={<CalendarPage />} />
                <Route path="/appointments" element={<AppointmentsPage />} />
                <Route path="/services" element={<ServicesPage />} />
                <Route path="/services/import" element={<ServiceImportPage />} />
                <Route path="/availability" element={<AvailabilityPage />} />
                <Route path="/clients" element={<ClientsPage />} />
                <Route path="/reviews" element={<ReviewsPage />} />
                <Route path="/settings" element={<SettingsPage />} />
                <Route path="*" element={<Navigate to="/" replace />} />
              </Routes>
            </Layout>
          </HeaderActionsProvider>
        </SidebarProvider>
      </OwnerGate>
    </ProtectedRoute>
  );
}

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          <Route element={<PublicLayout />}>
            <Route path="/book" element={<BookingHome />} />
            <Route path="/book/:serviceSlug" element={<ServiceBooking />} />
            <Route path="/cancel/:token" element={<CancelBooking />} />
            <Route path="/booking/:token" element={<CancelBooking />} />
            <Route path="/review/:token" element={<ReviewPage />} />
          </Route>
          <Route path="/*" element={<OwnerPanel />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}
