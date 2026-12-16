import { NavLink } from 'react-router-dom';
import { NAV_ITEMS } from './navigation';

/** Bottom bar on phones; the sidebar takes over from the md breakpoint. */
export default function MobileNavigation() {
  return (
    <div className="md:hidden fixed bottom-0 left-0 right-0 z-[90] border-t border-hud-border bg-[var(--chrome-bg)] backdrop-blur-md pb-[max(env(safe-area-inset-bottom),6px)] pt-1.5">
      <nav className="overflow-x-auto no-scrollbar px-1.5">
        <div className="flex min-w-max items-center justify-around gap-0">
          {NAV_ITEMS.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              end={item.end}
              className={({ isActive }) =>
                `flex min-h-[44px] min-w-[58px] flex-col items-center justify-center gap-0.5 rounded-lg px-1 transition-all ${
                  isActive ? 'bg-brand/20 text-text-main' : 'text-text-dimmed hover:text-text-main'
                }`
              }
            >
              <span className="material-symbols-outlined text-[18px] leading-none">{item.icon}</span>
              <span className="text-[9px] font-medium leading-none">{item.short}</span>
            </NavLink>
          ))}
        </div>
      </nav>
    </div>
  );
}
