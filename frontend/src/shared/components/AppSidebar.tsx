import { LogOut, Menu, PanelLeftClose, PanelLeftOpen, ShieldCheck, X } from 'lucide-react';
import { useEffect, useRef, useState, useSyncExternalStore, type ReactNode } from 'react';
import { Link, NavLink, useLocation } from 'react-router-dom';
import { useAuth } from '../../features/auth/context/AuthContext';
import { TooltipLayer } from './TooltipLayer';

const mobile = window.matchMedia('(max-width: 1040px)');
function watchWidth(update: () => void) {
  mobile.addEventListener('change', update);
  return () => mobile.removeEventListener('change', update);
}

interface Props {
  admin?: boolean;
  children: ReactNode;
  loggingOut: boolean;
  onLogout: () => void;
}

export function AppSidebar({ admin, children, loggingOut, onLogout }: Props) {
  const { user } = useAuth();
  const storageKey = 'cohortprep.sidebar.' + user?.id;
  const [compact, setCompact] = useState(() => {
    try { return localStorage.getItem(storageKey) === 'compact'; }
    catch { return false; }
  });
  const narrow = useSyncExternalStore(watchWidth, () => mobile.matches);
  const drawer = useRef<HTMLDialogElement>(null);
  const { key } = useLocation();
  const [open, setOpen] = useState(false);
  useEffect(() => { setOpen(false); }, [key, narrow]);
  useEffect(() => {
    const node = drawer.current;
    if (open && narrow) node?.showModal();
    else node?.close();
    return () => node?.close();
  }, [open, narrow]);

  function toggle() {
    if (narrow) return setOpen(false);
    setCompact(!compact);
    try { localStorage.setItem(storageKey, compact ? 'expanded' : 'compact'); }
    catch { /* Chế độ riêng tư có thể chặn lưu tùy chọn. */ }
  }

  const home = admin ? '/admin' : '/overview';
  const name = admin ? 'Quản trị ôn thi' : 'Trợ lý ôn thi';
  const label = narrow ? 'Đóng menu' : compact ? 'Mở rộng thanh bên' : 'Thu gọn thanh bên';
  const Toggle = narrow ? X : compact ? PanelLeftOpen : PanelLeftClose;
  const brand = (
    <Link to={home} className="brand-link" aria-label={name} data-rail-tip={name}>
      {admin ? <span className="brand-mark"><ShieldCheck size={20} /></span>
        : <img width="34" height="34" src="/hoc-vui/brand.svg" alt="" />}
      <span className="brand-name">{name}</span>
    </Link>
  );
  const account = user && (
    <NavLink to="/account" aria-label={'Tài khoản và bảo mật · ' + user.displayName}
      data-tip={narrow ? undefined : 'Tài khoản · ' + user.displayName}
      className={({ isActive }) => 'topbar-user-pill topbar-user-link' + (isActive ? ' active' : '')}>
      {user.avatarUrl ? <img src={user.avatarUrl} alt="" className="topbar-user-avatar" referrerPolicy="no-referrer" />
        : <b className="profile-initials" aria-hidden="true">
            {user.displayName.trim().split(/\s+/).slice(-2).map(word => word[0]).join('').toUpperCase()}
          </b>}
      <span>{user.displayName}<small>Tài khoản & bảo mật</small></span>
    </NavLink>
  );
  const rail = (
    <div className="topbar-inner" onClick={event => {
      if (narrow && (event.target as Element).closest('a')) setOpen(false);
    }}>
      <div className="rail-brand">
        {brand}
        <button type="button" className="rail-control" aria-label={label} data-tip={label}
          aria-expanded={narrow || !compact} aria-controls="rail-menu" onClick={toggle}><Toggle size={19} /></button>
      </div>
      <div className="rail-scroll" id="rail-menu">{children}</div>
      <div className="topbar-right">
        {admin ? <span className="topbar-user-pill" data-rail-tip={user?.displayName}>
          <ShieldCheck className="topbar-user-icon" size={20} /><span>{user?.displayName}<small>Quản trị viên</small></span>
        </span> : account}
        <button type="button" className="logout-btn" data-tip="Đăng xuất" aria-label="Đăng xuất"
          onClick={() => { setOpen(false); onLogout(); }} disabled={loggingOut}>
          {loggingOut ? <span className="spinner spinner-sm" aria-hidden="true" /> : <LogOut size={18} />}
        </button>
      </div>
    </div>
  );

  return (
    <>
      <a className="skip-main" href="#main-content">Đến nội dung chính</a>
      {narrow ? (
        <>
          <header className="mobile-bar">
            <button type="button" className="rail-control" aria-label="Mở menu" aria-expanded={open}
              aria-controls="app-menu" onClick={() => setOpen(true)}><Menu size={21} /></button>
            {brand}
            {!admin && account}
          </header>
          <dialog ref={drawer} className="topbar mobile-rail" id="app-menu" aria-label="Menu điều hướng"
            onCancel={() => setOpen(false)} onClick={event => { if (event.target === event.currentTarget) setOpen(false); }}>
            {rail}
          </dialog>
        </>
      ) : <header className={'topbar' + (compact ? ' is-compact' : '')}>{rail}</header>}
      <TooltipLayer />
    </>
  );
}
