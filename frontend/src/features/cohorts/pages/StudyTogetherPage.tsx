import { useToast } from '../../../shared/components/ToastProvider';
import {
  Check,
  Clock,
  Copy,
  FolderOpen,
  GraduationCap,
  LogIn,
  LogOut as LeaveIcon,
  MessageSquare,
  Plus,
  RefreshCw,
  Trash2,
  UserPlus,
  Users,
} from 'lucide-react';
import { useEffect, useState, type FormEvent } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { ApiError } from '../../../shared/api/httpClient';
import { ErrorAlert } from '../../../shared/components/Alerts';
import { EmptyState, LoadingState } from '../../../shared/components/States';
import {
  createCohort,
  deleteCohort,
  joinCohort,
  leaveCohort,
} from '../api/cohortsApi';
import { useStudentCohorts } from '../useCohorts';
import type { CohortSummary } from '../types';

type ActiveTab = 'classes' | 'friends' | 'room';

export function StudyTogetherPage() {
  const notify = useToast();
  const [activeTab, setActiveTab] = useState<ActiveTab>('classes');
  const { cohorts, setCohorts, loading, error, loadCohorts } = useStudentCohorts();
  const [actionError, setActionError] = useState<string | null>(null);

  // Create cohort form
  const [showCreateForm, setShowCreateForm] = useState(false);
  const [newName, setNewName] = useState('');
  const [newSubject, setNewSubject] = useState('');
  const [createError, setCreateError] = useState<string | null>(null);
  const [creating, setCreating] = useState(false);

  // Join by code form
  const [joinCode, setJoinCode] = useState('');
  const [joinError, setJoinError] = useState<string | null>(null);
  const [joining, setJoining] = useState(false);

  // Copy feedback + confirm delete/leave
  const [copiedCode, setCopiedCode] = useState<string | null>(null);
  const [confirmCohortId, setConfirmCohortId] = useState<number | null>(null);
  const [mutatingCohortId, setMutatingCohortId] = useState<number | null>(null);

  const { hash, key } = useLocation();
  useEffect(() => {
    if (hash.startsWith('#lop-') || hash === '#tham-gia') {
      setActiveTab('classes');
      const frame = requestAnimationFrame(() => document.getElementById(hash.slice(1))?.scrollIntoView({ block: 'center' }));
      return () => cancelAnimationFrame(frame);
    }
  }, [hash, key, loading]);

  async function handleCreateCohort(event: FormEvent) {
    event.preventDefault();
    setCreateError(null);

    const name = newName.trim();
    const subjectName = newSubject.trim();
    if (name.length < 2) {
      setCreateError('Tên lớp học phần phải có ít nhất 2 ký tự.');
      return;
    }
    if (subjectName.length < 2) {
      setCreateError('Tên môn học liên kết phải có ít nhất 2 ký tự.');
      return;
    }

    setCreating(true);
    try {
      const created = await createCohort({ name, subjectName });
      setCohorts((prev) => [created, ...prev]);
      setNewName('');
      setNewSubject('');
      setShowCreateForm(false);
      notify(
        `Đã tạo lớp "${created.name}" thành công. Mã mời lớp là ${created.joinCode}.`,
      );
    } catch (err) {
      if (err instanceof ApiError) {
        setCreateError(err.fieldErrors.name ?? err.fieldErrors.subjectName ?? err.message);
      } else {
        setCreateError('Không thể tạo lớp học phần mới. Vui lòng thử lại.');
      }
    } finally {
      setCreating(false);
    }
  }

  async function handleJoinCohort(event: FormEvent) {
    event.preventDefault();
    setJoinError(null);

    const code = joinCode.trim().toUpperCase();
    if (code.length < 4) {
      setJoinError('Vui lòng nhập mã lớp hợp lệ (ví dụ: CSDL02).');
      return;
    }

    setJoining(true);
    try {
      const joined = await joinCohort(code);
      setCohorts((prev) => [joined, ...prev]);
      setJoinCode('');
      notify(`Bạn đã tham gia lớp học phần "${joined.name}" (${joined.joinCode}).`);
    } catch (err) {
      if (err instanceof ApiError) {
        setJoinError(err.fieldErrors.joinCode ?? err.message);
      } else {
        setJoinError('Không thể tham gia lớp học phần. Vui lòng kiểm tra lại mã mời.');
      }
    } finally {
      setJoining(false);
    }
  }

  async function handleCopyCode(code: string) {
    try {
      await navigator.clipboard.writeText(code);
    } catch {
      setActionError('Không thể sao chép tự động. Hãy chọn và sao chép mã lớp.');
      return;
    }
    setActionError(null);
    setCopiedCode(code);
    notify(`Đã sao chép mã lớp ${code} để chia sẻ cho bạn học.`);
    window.setTimeout(() => {
      setCopiedCode((prev) => (prev === code ? null : prev));
    }, 2000);
  }

  async function handleRemoveCohort(cohort: CohortSummary) {
    setMutatingCohortId(cohort.id);
    setActionError(null);
    try {
      if (cohort.memberRole === 'OWNER') {
        await deleteCohort(cohort.id);
        notify(`Đã xóa lớp học phần "${cohort.name}".`);
      } else {
        await leaveCohort(cohort.id);
        notify(`Bạn đã rời khỏi lớp học phần "${cohort.name}".`);
      }
      setCohorts((prev) => prev.filter((c) => c.id !== cohort.id));
      setConfirmCohortId(null);
    } catch (err) {
      setActionError(
        err instanceof ApiError
          ? err.message
          : 'Không thể cập nhật trạng thái lớp học phần. Vui lòng thử lại.',
      );
    } finally {
      setMutatingCohortId(null);
    }
  }

  const totalMembers = cohorts.reduce((sum, c) => sum + c.memberCount, 0);

  return (
    <div className="section-stack">
      <div className="page-header banner-chat tint-sun">
        <div>
          <h1 className="page-title">Ôn tập chung</h1>
          <p className="page-subtitle">
            Tham gia lớp bằng mã mời hoặc tạo lớp mới để học cùng bạn bè.
          </p>
        </div>

        <button
          type="button"
          className="btn btn-primary"
          onClick={() => {
            setActiveTab('classes');
            setCreateError(null);
            setShowCreateForm((prev) => !prev);
          }}
        >
          <Plus size={18} />
          <span>Tạo lớp học phần</span>
        </button>
      </div>

      <div className="tabs-bar" role="tablist" aria-label="Phân mục ôn tập chung">
        <button
          type="button"
          role="tab"
          aria-selected={activeTab === 'classes'}
          className={`tab-btn${activeTab === 'classes' ? ' active' : ''}`}
          onClick={() => setActiveTab('classes')}
        >
          <GraduationCap size={17} />
          <span>Lớp học phần ({cohorts.length})</span>
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={activeTab === 'friends'}
          className={`tab-btn${activeTab === 'friends' ? ' active' : ''}`}
          onClick={() => setActiveTab('friends')}
        >
          <UserPlus size={17} />
          <span>Bạn bè</span>
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={activeTab === 'room'}
          className={`tab-btn${activeTab === 'room' ? ' active' : ''}`}
          onClick={() => setActiveTab('room')}
        >
          <MessageSquare size={17} />
          <span>Phòng ôn tập</span>
        </button>
      </div>

      {actionError && <ErrorAlert message={actionError} />}
      {error ? (
        <ErrorAlert
          message={error}
          action={
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              onClick={() => void loadCohorts()}
            >
              <RefreshCw size={14} />
              <span>Thử lại</span>
            </button>
          }
        />
      ) : null}

      {activeTab === 'classes' ? (
        <div className="section-stack">
          {showCreateForm ? (
            <form
              className="card create-cohort-card"
              onSubmit={handleCreateCohort}
              noValidate
            >
              <div className="create-cohort-grid">
                <div className="form-field">
                  <label className="form-label" htmlFor="cohort-name">
                    Tên lớp học phần
                  </label>
                  <input
                    id="cohort-name"
                    type="text"
                    className={`form-input form-input-sm${createError ? ' has-error' : ''}`}
                    placeholder="Ví dụ: Cơ sở dữ liệu — Nhóm 02"
                    value={newName}
                    onChange={(e) => {
                      setNewName(e.target.value);
                      if (createError) setCreateError(null);
                    }}
                    disabled={creating}
                    autoFocus
                  />
                </div>

                <div className="form-field">
                  <label className="form-label" htmlFor="cohort-subject">
                    Môn học liên kết
                  </label>
                  <input
                    id="cohort-subject"
                    type="text"
                    className={`form-input form-input-sm${createError ? ' has-error' : ''}`}
                    placeholder="Ví dụ: Cơ sở dữ liệu"
                    value={newSubject}
                    onChange={(e) => {
                      setNewSubject(e.target.value);
                      if (createError) setCreateError(null);
                    }}
                    disabled={creating}
                  />
                </div>

                <div className="create-cohort-actions">
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    onClick={() => setShowCreateForm(false)}
                    disabled={creating}
                  >
                    Hủy
                  </button>
                  <button
                    type="submit"
                    className="btn btn-primary btn-sm"
                    disabled={creating}
                  >
                    {creating ? (
                      <span className="spinner spinner-sm spinner-light" aria-hidden="true" />
                    ) : (
                      <Check size={15} />
                    )}
                    <span>Lưu lớp</span>
                  </button>
                </div>
              </div>
              {createError ? <ErrorAlert message={createError} /> : null}
            </form>
          ) : null}

          <section id="tham-gia" className={`card join-code-card${hash === '#tham-gia' ? ' is-target' : ''}`} aria-label="Tham gia bằng mã lớp">
            <div>
              <div className="join-code-title">Tham gia nhanh bằng mã lớp</div>
              <p className="join-code-desc">
                Nhập mã mời 6 ký tự từ bạn cùng lớp hoặc giảng viên để vào lớp học phần.
              </p>
            </div>

            <form className="join-code-form" onSubmit={handleJoinCohort} noValidate>
              <div className="join-code-input-row">
                <input
                  type="text"
                  maxLength={16}
                  className={`form-input form-input-sm join-code-input${joinError ? ' has-error' : ''}`}
                  placeholder="Nhập mã lớp (VD: AB12CD)"
                  value={joinCode}
                  onChange={(e) => {
                    setJoinCode(e.target.value.toUpperCase());
                    if (joinError) setJoinError(null);
                  }}
                  disabled={joining}
                  aria-label="Mã mời lớp học phần"
                />
                <button type="submit" className="btn btn-primary btn-sm" disabled={joining}>
                  {joining ? (
                    <span className="spinner spinner-sm spinner-light" aria-hidden="true" />
                  ) : (
                    <LogIn size={16} />
                  )}
                  <span>Tham gia lớp</span>
                </button>
              </div>
              {joinError ? <span className="field-error">{joinError}</span> : null}
            </form>
          </section>

          <div className="card-section-head">
            <h2 className="card-section-title">Các lớp học phần đang tham gia</h2>
            <span className="sidebar-count tabular-nums">
              {cohorts.length} lớp · {totalMembers} lượt thành viên
            </span>
          </div>

          {loading ? (
            <LoadingState label="Đang tải danh sách lớp học phần..." />
          ) : cohorts.length === 0 ? (
            <EmptyState
              icon={<Users size={24} />}
              title="Bạn chưa tham gia lớp học phần nào"
              description="Tạo lớp học phần đầu tiên để nhận mã mời 6 ký tự chia sẻ cho bạn học, hoặc nhập mã lớp từ bạn bè ở ô phía trên."
              action={
                <button
                  type="button"
                  className="btn btn-primary"
                  onClick={() => setShowCreateForm(true)}
                >
                  <Plus size={16} />
                  <span>Tạo lớp học phần đầu tiên</span>
                </button>
              }
            />
          ) : (
            <div className="cohort-grid">
              {cohorts.map((cohort) => {
                const isOwner = cohort.memberRole === 'OWNER';
                const isConfirming = confirmCohortId === cohort.id;
                const isMutating = mutatingCohortId === cohort.id;
                return (
                  <article id={`lop-${cohort.id}`} key={cohort.id} className={`card cohort-card${hash === '#lop-' + cohort.id ? ' is-target' : ''}`}>
                    <div className="cohort-card-body">
                      <div className="cohort-card-top">
                        <span className={`pill ${isOwner ? 'pill-blue' : 'pill-neutral'}`}>
                          {isOwner ? 'Quản trị lớp' : 'Thành viên'}
                        </span>
                        <button
                          type="button"
                          className="join-code-chip"
                          onClick={() => void handleCopyCode(cohort.joinCode)}
                          title="Nhấn để sao chép mã lớp"
                        >
                          {copiedCode === cohort.joinCode ? (
                            <Check size={13} />
                          ) : (
                            <Copy size={13} />
                          )}
                          <span>{cohort.joinCode}</span>
                        </button>
                      </div>

                      <h3 className="cohort-card-title">{cohort.name}</h3>
                      <p className="cohort-card-sub">
                        Môn: {cohort.subjectName} · Tạo bởi {cohort.ownerDisplayName}
                      </p>

                      <div className="cohort-stats-row">
                        <div className="cohort-stat-box">
                          <span className="cohort-stat-num">{cohort.memberCount}</span>
                          <span className="cohort-stat-label">Thành viên</span>
                        </div>
                        <div className="cohort-stat-box">
                          <span className="cohort-stat-num">0</span>
                          <span className="cohort-stat-label">Bộ đề lớp</span>
                        </div>
                      </div>
                    </div>

                    {isConfirming ? (
                      <div className="confirm-inline-bar">
                        <span>
                          {isOwner
                            ? 'Xác nhận xóa lớp học phần này?'
                            : 'Xác nhận rời khỏi lớp học phần này?'}
                        </span>
                        <div style={{ display: 'flex', gap: 6 }}>
                          <button
                            type="button"
                            className="btn btn-danger-outline btn-sm"
                            disabled={isMutating}
                            onClick={() => void handleRemoveCohort(cohort)}
                          >
                            {isMutating ? (
                              <span className="spinner spinner-sm" aria-hidden="true" />
                            ) : null}
                            <span>{isOwner ? 'Xóa lớp' : 'Rời lớp'}</span>
                          </button>
                          <button
                            type="button"
                            className="btn btn-secondary btn-sm"
                            disabled={isMutating}
                            onClick={() => setConfirmCohortId(null)}
                          >
                            Hủy
                          </button>
                        </div>
                      </div>
                    ) : (
                      <div className="cohort-card-footer">
                        <Link to="/question-bank" className="btn btn-primary btn-sm" style={{ flex: 1 }}>
                          <FolderOpen size={15} />
                          <span>Kho đề lớp</span>
                        </Link>
                        <button
                          type="button"
                          className="btn btn-secondary btn-sm"
                          onClick={() => setConfirmCohortId(cohort.id)}
                          title={isOwner ? 'Xóa lớp học phần' : 'Rời khỏi lớp học phần'}
                        >
                          {isOwner ? <Trash2 size={15} /> : <LeaveIcon size={15} />}
                          <span>{isOwner ? 'Xóa' : 'Rời lớp'}</span>
                        </button>
                      </div>
                    )}
                  </article>
                );
              })}
            </div>
          )}
        </div>
      ) : activeTab === 'friends' ? (
        <section className="state-card state-card-solid">
          <div className="state-icon" aria-hidden="true">
            <UserPlus size={22} />
          </div>
          <span className="pill pill-blue">
            <Clock size={13} />
            <span>Sắp ra mắt · Giai đoạn Ôn tập chung</span>
          </span>
          <h2 className="state-title">Kết bạn &amp; Mời ôn tập chung</h2>
          <p className="state-desc">
            Tính năng tìm bạn theo tên người dùng, duyệt lời mời kết bạn và chọn bộ đề mời cùng ôn sẽ được mở sau khi hoàn thiện Kho câu hỏi và Lượt làm bài.
          </p>
          <button
            type="button"
            className="btn btn-secondary btn-sm"
            onClick={() => setActiveTab('classes')}
          >
            Quay lại Lớp học phần
          </button>
        </section>
      ) : (
        <section className="state-card state-card-solid">
          <div className="state-icon" aria-hidden="true">
            <MessageSquare size={22} />
          </div>
          <span className="pill pill-blue">
            <Clock size={13} />
            <span>Sắp ra mắt · Giai đoạn Ôn tập chung</span>
          </span>
          <h2 className="state-title">Phòng ôn tập &amp; Thảo luận theo câu</h2>
          <p className="state-desc">
            Phòng ôn tập nhóm cho phép cùng làm một bộ câu hỏi, đối chiếu trạng thái nộp bài và thảo luận lời giải chi tiết theo từng câu.
          </p>
          <button
            type="button"
            className="btn btn-secondary btn-sm"
            onClick={() => setActiveTab('classes')}
          >
            Quay lại Lớp học phần
          </button>
        </section>
      )}
    </div>
  );
}
