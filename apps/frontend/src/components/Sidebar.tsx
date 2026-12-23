import { NavLink } from 'react-router-dom';
import { useSidebar } from '../contexts/SidebarContext';
import { NAV_ITEMS } from './navigation';
import { t } from '../i18n';

export default function Sidebar() {
  const { isCollapsed, toggleSidebar } = useSidebar();

  return (
    <aside
      className={`h-full flex flex-col border-r border-hud-border bg-card-bg transition-[width] duration-200 ${isCollapsed ? 'w-[64px]' : 'w-[220px]'}`}
    >
      <nav className="flex-1 flex flex-col gap-1 p-2 pt-3">
        {NAV_ITEMS.map((item) => (
          <NavLink
            key={item.to}
            to={item.to}
            end={item.end}
            title={isCollapsed ? item.label : undefined}
            className={({ isActive }) =>
              `flex items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium transition-colors ${
                isActive ? 'bg-brand/15 text-text-main' : 'text-text-dimmed hover:text-text-main hover:bg-hover'
              }`
            }
          >
            <span className="material-symbols-outlined text-[20px]">{item.icon}</span>
            {!isCollapsed && <span className="truncate">{item.label}</span>}
          </NavLink>
        ))}
      </nav>
      <button
        onClick={toggleSidebar}
        className="m-2 flex items-center justify-center rounded-lg py-2 text-text-dimmed hover:text-text-main hover:bg-hover"
        aria-label={isCollapsed ? t('o.expandSidebar') : t('o.collapseSidebar')}
      >
        <span className="material-symbols-outlined text-[20px]">
          {isCollapsed ? 'left_panel_open' : 'left_panel_close'}
        </span>
      </button>
    </aside>
  );
}
