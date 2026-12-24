import { useTranslation } from 'react-i18next';
import { BrowserRouter, Navigate, Outlet, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './contexts/AuthContext';
import { SidebarProvider } from './contexts/SidebarContext';
import ProtectedRoute from './components/Auth/ProtectedRoute';
import Layout from './components/Layout';
import OwnerGate from './components/Auth/OwnerGate';
import { HeaderActionsProvider } from './contexts/HeaderActionsContext';
import CalendarPage from './pages/owner/CalendarPage';
import AppointmentsPage from './pages/owner/AppointmentsPage';
import ServicesPage from './pages/owner/ServicesPage';
import GroupsPage from './pages/owner/GroupsPage';
import ServiceImportPage from './pages/owner/ServiceImportPage';
import AvailabilityPage from './pages/owner/AvailabilityPage';
import ClientsPage from './pages/owner/ClientsPage';
import ReviewsPage from './pages/owner/ReviewsPage';
import SettingsPage from './pages/owner/SettingsPage';
import PublicLayout from './components/public/PublicLayout';
import BookingHome from './pages/public/BookingHome';
import LinkBooking from './pages/public/LinkBooking';
import CancelBooking from './pages/public/CancelBooking';
import ReviewPage from './pages/public/ReviewPage';
import AdminPage from './pages/admin/AdminPage';
import InvitePage from './pages/InvitePage';
import ResetPasswordPage from './pages/ResetPasswordPage';
import WelcomePage from './pages/WelcomePage';
import LandingPage from './pages/landing/LandingPage';
import { useAuth } from './contexts/AuthContext';

/** The root: the public page for visitors, the panel once signed in. */
function Home() {
  const { isAuthenticated, loading } = useAuth();
  if (!loading && !isAuthenticated) return <LandingPage />;
  return <OwnerPanel />;
}

function OwnerPanel() {
  return (
    <ProtectedRoute>
      <OwnerGate>
        <SidebarProvider>
          <HeaderActionsProvider>
            <Layout>
              <Outlet />
            </Layout>
          </HeaderActionsProvider>
        </SidebarProvider>
      </OwnerGate>
    </ProtectedRoute>
  );
}

/**
 * The panel's own pages are named routes, so they win over a business address (/<business>), which is any other
 * single segment. Business addresses can never take these names (the backend keeps the same list).
 */
export default function App() {
  // Pages translate with the plain t(); remounting them on a language change keeps every text current.
  const { i18n } = useTranslation();
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes key={i18n.language}>
          <Route element={<PublicLayout />}>
            <Route path="/book" element={<BookingHome />} />
            <Route path="/book/:linkSlug" element={<LinkBooking />} />
            <Route path="/cancel/:token" element={<CancelBooking />} />
            <Route path="/booking/:token" element={<CancelBooking />} />
            <Route path="/review/:token" element={<ReviewPage />} />
            <Route path="/demo/:linkSlug" element={<LinkBooking />} />
            <Route path="/:businessSlug" element={<BookingHome />} />
          </Route>
          <Route path="/invite/:token" element={<InvitePage />} />
          <Route path="/reset-password" element={<ResetPasswordPage />} />
          <Route
            path="/login"
            element={
              <ProtectedRoute>
                <Navigate to="/" replace />
              </ProtectedRoute>
            }
          />
          <Route
            path="/welcome"
            element={
              <ProtectedRoute>
                <WelcomePage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/admin"
            element={
              <ProtectedRoute>
                <AdminPage />
              </ProtectedRoute>
            }
          />
          <Route element={<Home />}>
            <Route path="/" element={<CalendarPage />} />
          </Route>
          <Route element={<OwnerPanel />}>
            <Route path="/appointments" element={<AppointmentsPage />} />
            <Route path="/services" element={<ServicesPage />} />
            <Route path="/services/import" element={<ServiceImportPage />} />
            <Route path="/groups" element={<GroupsPage />} />
            <Route path="/availability" element={<AvailabilityPage />} />
            <Route path="/clients" element={<ClientsPage />} />
            <Route path="/reviews" element={<ReviewsPage />} />
            <Route path="/settings" element={<SettingsPage />} />
          </Route>
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}
