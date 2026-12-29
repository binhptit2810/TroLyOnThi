import { createContext, useContext, useEffect, useState, type ReactNode } from 'react';
import { PawPrint, RotateCw } from 'lucide-react';
import { ApiError } from '../../shared/api/httpClient';
import { useAuth } from '../auth/context/AuthContext';
import { useToast } from '../../shared/components/ToastProvider';
import { PetArt } from './PetArt';
import { PetEditor } from './PetEditor';
import { FloatingPet } from './FloatingPet';
import { getProfile, savePet, skipPet, type Pet, type Profile } from './petApi';
import './pets.css';

const PetContext = createContext<{
  profile: Profile | null; failed: boolean; edit: () => void; retry: () => void; busy: boolean;
} | null>(null);

export function PetProvider({ children }: { children: ReactNode }) {
  const { user } = useAuth();
  if (user?.role !== 'STUDENT') return children;
  return <StudentPetProvider key={user.id}>{children}</StudentPetProvider>;
}

function StudentPetProvider({ children }: { children: ReactNode }) {
  const [profile, setProfile] = useState<Profile | null>(null);
  const [reload, setReload] = useState(0);
  const [failed, setFailed] = useState(false);
  const [editing, setEditing] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const toast = useToast();

  useEffect(() => {
    const controller = new AbortController();
    setFailed(false);
    getProfile(controller.signal).then(value => {
      if (!controller.signal.aborted) {
        setProfile(value);
        setEditing(value.onboarding);
      }
    }).catch(() => {
      if (!controller.signal.aborted) {
        setFailed(true);
        toast('Chưa tải được bạn đồng hành. Thử lại trong Tài khoản.', 'error');
      }
    });
    return () => controller.abort();
  }, [reload, toast]);

  function edit() {
    setError('');
    setEditing(true);
  }

  async function persist(pet: Pet | null) {
    if (busy) return;
    setBusy(true);
    setError('');
    try {
      const updated = await (pet ? savePet(pet) : skipPet());
      setProfile(updated);
      setEditing(false);
      if (editing && pet) toast('Đã lưu bạn đồng hành.');
    } catch (err) {
      const message = err instanceof ApiError ? err.message : 'Chưa lưu được bạn đồng hành.';
      if (editing && pet) setError(message);
      else {
        toast(message, 'error');
        setEditing(false);
      }
    } finally {
      setBusy(false);
    }
  }

  return <PetContext.Provider value={{ profile, failed, edit, retry: () => setReload(v => v + 1), busy }}>
    {children}
    {profile && editing && <PetEditor pet={profile.pet} onboarding={profile.onboarding}
      busy={busy} error={error} save={persist}
      close={() => profile.onboarding ? void persist(null) : setEditing(false)} />}
    {profile?.pet?.visible && <FloatingPet pet={profile.pet} edit={edit} busy={busy} save={persist} />}
  </PetContext.Provider>;
}

export function PetAccountCard() {
  const state = useContext(PetContext);
  if (!state) return null;
  const pet = state.profile?.pet;
  return <section className="card pet-account">
    {pet ? <PetArt pet={pet} /> : <PawPrint size={32} />}
    <div>
      <h2 className="account-card-title">Bạn đồng hành{pet ? ' · ' + pet.name : ''}</h2>
      <p className="account-card-desc">{state.failed ? 'Chưa tải được cài đặt.' : !state.profile ? 'Đang tải…'
        : !pet ? 'Chọn một người bạn nhỏ để học cùng bạn.' : pet.visible ? 'Đang hiển thị trên trang học.' : 'Đang ẩn.'}</p>
    </div>
    <button className="btn btn-secondary" disabled={state.busy || (!state.failed && !state.profile)}
      onClick={state.failed ? state.retry : state.edit}>
      {state.failed ? <><RotateCw size={16} /> Thử lại</> : pet ? 'Tùy chỉnh' : 'Chọn bạn đồng hành'}
    </button>
  </section>;
}
