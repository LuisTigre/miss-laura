import type { ReactNode } from 'react';
import { useLocation } from 'react-router-dom';
import Header from './Header';
import Sidebar from './Sidebar';
import MobileNavigation from './MobileNavigation';
import { titleFor } from './navigation';

export default function Layout({ children }: { children: ReactNode }) {
  const { pathname } = useLocation();

  return (
    <div className="h-dvh w-full flex flex-col overflow-hidden bg-main-bg">
      <Header title={titleFor(pathname)} />
      <div className="flex flex-1 overflow-hidden min-h-0">
        <div className="hidden md:block">
          <Sidebar />
        </div>
        <main className="flex-1 overflow-y-auto pb-20 md:pb-0 text-text-main">{children}</main>
      </div>
      <MobileNavigation />
    </div>
  );
}
