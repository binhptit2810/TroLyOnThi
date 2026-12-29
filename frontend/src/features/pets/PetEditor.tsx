import { ArrowLeft, ArrowRight, Check, X } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import { PetArt } from './PetArt';
import { accessories, coats, colors, edges, initialPet, species, type Pet, type Species } from './petApi';

const variants: Record<Species, Partial<Pet>> = {
  bird: { coat: 'blue', accessory: 'glasses' },
  cat: { coat: 'orange' }, dog: { coat: 'mint' }, rabbit: { coat: 'pink' }, bear: { coat: 'purple' },
};
const keys = <T extends object>(map: T) => Object.keys(map) as (keyof T)[];

interface Props {
  pet: Pet | null;
  onboarding: boolean;
  busy: boolean;
  error: string;
  close: () => void;
  save: (value: Pet) => void;
}

export function PetEditor({ pet, onboarding, busy, error, close, save }: Props) {
  const ref = useRef<HTMLDialogElement>(null);
  const [choosing, setChoosing] = useState(!pet);
  const [draft, setDraft] = useState(pet ?? initialPet);
  const update = (patch: Partial<Pet>) => setDraft(current => ({ ...current, ...patch }));
  useEffect(() => {
    const dialog = ref.current!;
    dialog.showModal();
    return () => dialog.close();
  }, []);
  useEffect(() => {
    ref.current?.querySelector<HTMLElement>(choosing ? '[aria-pressed=true]' : 'input')?.focus();
  }, [choosing]);

  return <dialog className="pet-editor" ref={ref} aria-labelledby="pet-title"
    onCancel={event => { event.preventDefault(); if (!busy) close(); }}>
    <div className="pet-line">
      <strong><img src="/hoc-vui/brand.svg" alt="" /> Trợ lý ôn thi</strong>
      <button className="btn btn-secondary" disabled={busy} onClick={close}>
        {onboarding ? 'Để sau' : 'Đóng'} <X size={16} />
      </button>
    </div>
    <div className="pet-heading">
      <small>{pet ? 'Bạn đồng hành của tôi' : 'Bước ' + (choosing ? 1 : 2) + ' / 2'}</small>
      <h1 id="pet-title">{choosing ? 'Ai sẽ học cùng bạn?' : pet ? 'Chỉnh sửa bạn đồng hành' : 'Đặt tên cho bạn nhỏ'}</h1>
      <p>{choosing ? 'Chọn một người bạn để hỏi bài và cùng bạn giữ chuỗi ngày học.' :
        'Kéo bạn nhỏ đến một trong bốn cạnh màn hình. Nhấn để trò chuyện.'}</p>
    </div>
    {choosing ? <>
      <div className="pet-picks">
        {keys(species).map(kind => {
          const selected = draft.species === kind;
          const option = { ...draft, accessory: 'none' as const, ...variants[kind], species: kind };
          return <button key={kind} aria-pressed={selected} disabled={busy}
            onClick={() => update(selected ? {} : option)}>
            {selected && <Check size={22} />}
            <span style={{ background: colors[option.coat] + '26' }}><PetArt pet={option} /></span>
            {species[kind]}
          </button>;
        })}
      </div>
      <div className="pet-actions"><button className="btn btn-primary" disabled={busy}
        onClick={() => setChoosing(false)}>Tiếp tục <ArrowRight size={17} /></button></div>
      <p className="pet-foot">Bạn có thể đổi hoặc ẩn bạn đồng hành trong Tài khoản.</p>
    </> : <form onSubmit={event => {
      event.preventDefault();
      if (!busy && draft.name.trim()) save({ ...draft, name: draft.name.trim() });
    }}>
      <div className="pet-edit-grid">
        <div className="pet-poster">
          <strong>Chào bạn, mình là {draft.name.trim() || '…'}!</strong>
          <PetArt pet={draft} />
          <b>{species[draft.species]} · {accessories[draft.accessory]}</b>
        </div>
        <fieldset className="pet-fields" disabled={busy}>
          <label>Tên bạn đồng hành
            <input required maxLength={20} value={draft.name} onChange={e => update({ name: e.target.value })} />
          </label>
          <b>Màu lông</b>
          <div className="pet-options">
            {keys(colors).map(c => <button type="button" key={c} aria-label={coats[c]} title={coats[c]}
              className="pet-color" style={{ background: colors[c] }} aria-pressed={draft.coat === c}
              onClick={() => update({ coat: c })}>{draft.coat === c && <Check size={18} />}</button>)}
          </div>
          <b>Phụ kiện</b>
          <div className="pet-options">{keys(accessories).map(a =>
            <button type="button" key={a} aria-pressed={a === draft.accessory}
              onClick={() => update({ accessory: a })}>{accessories[a]}</button>)}</div>
          <b>Cạnh màn hình</b>
          <div className="pet-options">{keys(edges).map(edge =>
            <button type="button" key={edge} aria-pressed={edge === draft.edge}
              onClick={() => update({ edge, percent: 50 })}>{edges[edge]}</button>)}</div>
          <label className="pet-check"><input type="checkbox" checked={draft.visible}
            onChange={e => update({ visible: e.target.checked })} /> Hiển thị trên trang học</label>
        </fieldset>
      </div>
      <div className="pet-actions">
        <button type="button" className="btn btn-secondary" disabled={busy} onClick={() => setChoosing(true)}>
          <ArrowLeft size={16} /> Chọn lại
        </button>
        <button className="btn btn-primary" disabled={busy || !draft.name.trim()}>
          {busy ? 'Đang lưu…' : pet ? 'Lưu thay đổi' : 'Bắt đầu học'}
        </button>
      </div>
    </form>}
    {error && <p className="pet-error" role="alert">{error}</p>}
  </dialog>;
}
