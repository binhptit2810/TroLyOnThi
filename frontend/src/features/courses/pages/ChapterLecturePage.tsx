import {
  AlignCenter,
  AlignLeft,
  AlignRight,
  ArrowLeft,
  Bold,
  Check,
  Code,
  Eraser,
  FileText,
  FileUp,
  Highlighter,
  ImagePlus,
  Italic,
  List,
  ListOrdered,
  Quote,
  Redo2,
  RefreshCw,
  Save,
  Strikethrough,
  Underline,
  Undo2,
} from 'lucide-react';
import {
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ChangeEvent,
  type ClipboardEvent,
  type DragEvent,
} from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { LectureExitDialog } from '../components/LectureExitDialog';
import { ApiError } from '../../../shared/api/httpClient';
import { ErrorAlert, WarningAlert } from '../../../shared/components/Alerts';
import { LoadingState } from '../../../shared/components/States';
import { useToast } from '../../../shared/components/ToastProvider';
import {
  extractLectureDocument,
  getChapterLecture,
  importLectureImageFromUrl,
  updateChapterLecture,
  uploadLectureImage,
} from '../api/coursesApi';
import type { ChapterLecture, LectureDocumentExtraction } from '../types';
import {
  dataUrlToImageFile,
  extractLectureStats,
  normalizeInitialLectureHtml,
  sanitizeLectureHtml,
} from '../utils/lectureHtml';

const MAX_HTML_CHARS = 500_000;
const MAX_IMAGE_BYTES = 5 * 1024 * 1024;
const MAX_DOCUMENT_BYTES = 10 * 1024 * 1024;

function isSupportedDocumentFile(file: File): boolean {
  const lower = file.name.toLowerCase();
  return (
    lower.endsWith('.pdf') ||
    lower.endsWith('.docx') ||
    lower.endsWith('.txt') ||
    lower.endsWith('.md')
  );
}

const TEXT_COLORS = [
  { label: 'Mặc định', value: '#0f172a' },
  { label: 'Xanh dương', value: '#2563eb' },
  { label: 'Đỏ', value: '#dc2626' },
  { label: 'Xanh lá', value: '#15803d' },
  { label: 'Cam', value: '#ea580c' },
  { label: 'Tím', value: '#7c3aed' },
];

const HIGHLIGHT_COLORS = [
  { label: 'Không tô sáng', value: 'transparent' },
  { label: 'Vàng', value: '#fef08a' },
  { label: 'Xanh nhạt', value: '#dbeafe' },
  { label: 'Xanh lá nhạt', value: '#dcfce7' },
  { label: 'Hồng nhạt', value: '#fce7f3' },
];

function formatVietnameseDateTime(iso: string | null): string | null {
  if (!iso) return null;
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return null;
  return new Intl.DateTimeFormat('vi-VN', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(date);
}

export function ChapterLecturePage() {
  const { courseId, chapterId } = useParams();
  return <LectureEditor key={courseId + '/' + chapterId} />;
}

function LectureEditor() {
  const { courseId: rawCourseId, chapterId: rawChapterId } = useParams();
  const navigate = useNavigate();
  const notify = useToast();

  const courseId = useMemo(() => {
    const parsed = Number(rawCourseId);
    return Number.isInteger(parsed) && parsed > 0 ? parsed : null;
  }, [rawCourseId]);

  const chapterId = useMemo(() => {
    const parsed = Number(rawChapterId);
    return Number.isInteger(parsed) && parsed > 0 ? parsed : null;
  }, [rawChapterId]);

  const initialHtml = useRef('');
  const [autoSaving, setAutoSaving] = useState(false);
  const [conflict, setConflict] = useState('');
  const [autoError, setAutoError] = useState('');
  const editorRef = useRef<HTMLDivElement | null>(null);
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const docInputRef = useRef<HTMLInputElement | null>(null);

  const [lecture, setLecture] = useState<ChapterLecture | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);

  const [savedHtml, setSavedHtml] = useState('');
  const [currentHtml, setCurrentHtml] = useState('');
  const [saving, setSaving] = useState(false);
  const [saveError, setSaveError] = useState<string | null>(null);
  const [convertingImages, setConvertingImages] = useState(0);
  const [extractingDoc, setExtractingDoc] = useState(false);
  const [extractionWarning, setExtractionWarning] = useState<string | null>(null);
  const [pendingExtraction, setPendingExtraction] = useState<LectureDocumentExtraction | null>(
    null,
  );
  const [isDragOver, setIsDragOver] = useState(false);

  const syncFromEditor = useCallback(() => {
    const raw = editorRef.current?.innerHTML ?? '';
    setCurrentHtml(raw);
  }, []);

  const loadLecture = useCallback(
    async (signal?: AbortSignal) => {
      if (!courseId || !chapterId) {
        setLoadError('Đường dẫn bài giảng không hợp lệ.');
        setLoading(false);
        return;
      }
      setLoading(true);
      setLoadError(null);
      setSaveError(null);
      try {
        const data = await getChapterLecture(courseId, chapterId, signal);
        const normalized = normalizeInitialLectureHtml(data.lectureContent);
        initialHtml.current = normalized;
        setLecture(data);
        setSavedHtml(normalized);
        setCurrentHtml(normalized);
      } catch (err) {
        if (err instanceof DOMException && err.name === 'AbortError') return;
        setLecture(null);
        setLoadError(
          err instanceof ApiError
            ? err.message
            : 'Không thể tải nội dung bài giảng. Vui lòng thử lại.',
        );
      } finally {
        if (!signal?.aborted) {
          setLoading(false);
        }
      }
    },
    [courseId, chapterId],
  );

  useEffect(() => {
    const controller = new AbortController();
    void loadLecture(controller.signal);
    return () => controller.abort();
  }, [loadLecture]);

  // Nạp HTML ban đầu vào vùng contentEditable sau khi tải xong
  useEffect(() => {
    if (!loading && editorRef.current) {
      editorRef.current.innerHTML = initialHtml.current;
    }
  }, [loading]);

  const stats = useMemo(() => extractLectureStats(currentHtml), [currentHtml]);
  const isOverLimit = currentHtml.length > MAX_HTML_CHARS;
  const busy = saving || autoSaving || convertingImages > 0 || extractingDoc;
  const isDirty = sanitizeLectureHtml(currentHtml) !== sanitizeLectureHtml(savedHtml);
  const formattedUpdatedAt = formatVietnameseDateTime(lecture?.lectureUpdatedAt ?? null);

  const canSave = !conflict && (isDirty || lecture?.autoSaved);
  const handleSave = useCallback(async (autoSave = false) => {
    if (!courseId || !chapterId || !lecture || conflict || busy || loading) return false;
    setSaveError(null);

    setAutoError('');
    const snapshot = editorRef.current?.innerHTML ?? currentHtml;
    const cleaned = sanitizeLectureHtml(snapshot);
    if (cleaned.length > MAX_HTML_CHARS) {
      setSaveError('Nội dung bài giảng vượt quá giới hạn lưu trữ (500.000 ký tự HTML).');
      return false;
    }

    if (autoSave) setAutoSaving(true);
    else setSaving(true);
    try {
      // Ghi rõ dạng HTML cho cả dòng văn bản đơn, kể cả khi có ký tự đặc biệt.
      const html = cleaned && !cleaned.includes('<') && cleaned.length + 7 <= MAX_HTML_CHARS
        ? `<p>${cleaned}</p>`
        : cleaned;
      const updated = await updateChapterLecture(courseId, chapterId, html, lecture.version, autoSave);
      setLecture(updated);
      if (autoSave) {
        // Acknowledge only what was sent. Keep the selection and any newer input intact.
        setSavedHtml(snapshot);
        return true;
      }
      if (updated.hasLecture && (isDirty || lecture.autoSaved)) window.dispatchEvent(new Event('study-completed'));
      const normalized = normalizeInitialLectureHtml(updated.lectureContent);
      setSavedHtml(normalized);
      setCurrentHtml(normalized);
      if (editorRef.current) {
        editorRef.current.innerHTML = normalized;
      }
      notify(
        updated.hasLecture
          ? 'Đã lưu nội dung bài giảng.'
          : 'Đã xóa nội dung bài học.',
      );
      return true;
    } catch (err) {
      if (err instanceof ApiError && err.status === 409) {
        setConflict(err.message);
      } else if (autoSave) {
        setAutoError('Chưa tự lưu được. Hãy kiểm tra kết nối và nhấn Lưu để thử lại.');
      } else if (err instanceof ApiError) {
        setSaveError(err.fieldErrors.lectureContent ?? err.message);
      } else {
        setSaveError('Không thể lưu nội dung bài giảng. Vui lòng thử lại.');
      }
      return false;
    } finally {
      setAutoSaving(false);
      setSaving(false);
    }
  }, [courseId, chapterId, busy, loading, currentHtml, isDirty, notify, lecture, conflict]);

  useEffect(() => {
    if (!isDirty || busy || isOverLimit || loading || conflict || autoError || pendingExtraction || saveError) return;
    const timer = window.setTimeout(() => void handleSave(true), 900);
    return () => window.clearTimeout(timer);
  }, [isDirty, busy, isOverLimit, loading, conflict, autoError, pendingExtraction, saveError, handleSave]);

  // Hỗ trợ phím tắt Ctrl+S / Cmd+S để lưu nhanh
  useEffect(() => {
    function onKeyDown(event: KeyboardEvent) {
      if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 's') {
        event.preventDefault();
        if (canSave && !saving && !loading && convertingImages === 0) {
          void handleSave();
        }
      }
    }
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [handleSave, canSave, saving, loading, convertingImages]);

  function runCommand(command: string, value?: string) {
    editorRef.current?.focus();
    document.execCommand(command, false, value);
    syncFromEditor();
  }

  function insertHtmlAtSelection(html: string) {
    const editor = editorRef.current;
    if (!editor) return;
    editor.focus();
    const inserted = document.execCommand('insertHTML', false, html);
    if (!inserted) {
      editor.innerHTML += html;
    }
    syncFromEditor();
  }

  const uploadAndInsertFiles = useCallback(
    async (files: File[]) => {
      if (!courseId || !chapterId || files.length === 0) return;
      const imageFiles = files.filter((file) => file.type.startsWith('image/'));
      if (imageFiles.length === 0) return;

      setSaveError(null);
      setConvertingImages((prev) => prev + imageFiles.length);
      let uploadedCount = 0;

      for (const file of imageFiles) {
        if (file.size > MAX_IMAGE_BYTES) {
          setSaveError(`Ảnh "${file.name}" vượt quá giới hạn 5 MB.`);
          setConvertingImages((prev) => Math.max(0, prev - 1));
          continue;
        }
        try {
          const asset = await uploadLectureImage(courseId, chapterId, file);
          const safeAlt = file.name.replace(/"/g, '&quot;');
          insertHtmlAtSelection(
            `<figure class="lecture-figure"><img src="${asset.url}" alt="${safeAlt}" /></figure><p><br /></p>`,
          );
          uploadedCount += 1;
        } catch (err) {
          setSaveError(
            err instanceof ApiError
              ? err.message
              : `Không thể tải ảnh "${file.name}". Vui lòng thử lại.`,
          );
        } finally {
          setConvertingImages((prev) => Math.max(0, prev - 1));
        }
      }

      if (uploadedCount > 0) {
        notify(
          uploadedCount === 1
            ? 'Đã chèn ảnh vào bài giảng.'
            : `Đã chèn ${uploadedCount} ảnh vào bài giảng.`,
        );
      }
    },
    [courseId, chapterId, notify],
  );

  /**
   * Tự động chuyển toàn bộ ảnh dán từ trang web khác (URL ngoài hoặc data:image base64)
   * sang ảnh lưu nội bộ trên server để không bị lỗi hotlink hoặc mất ảnh.
   */
  const convertExternalImagesInEditor = useCallback(async () => {
    const editor = editorRef.current;
    if (!editor || !courseId || !chapterId) return;

    const images = Array.from(editor.querySelectorAll('img')).filter((img) => {
      const src = (img.getAttribute('src') ?? '').trim();
      if (!src || src.startsWith('/api/v1/courses/')) return false;
      return /^data:image\//i.test(src) || /^https?:\/\//i.test(src);
    });

    if (images.length === 0) return;

    setConvertingImages((prev) => prev + images.length);
    let converted = 0;
    let failed = 0;

    await Promise.all(
      images.map(async (img, idx) => {
        const src = (img.getAttribute('src') ?? '').trim();
        img.setAttribute('data-converting', 'true');
        try {
          if (/^data:image\//i.test(src)) {
            const file = dataUrlToImageFile(src, idx + 1);
            if (!file || file.size > MAX_IMAGE_BYTES) {
              failed += 1;
              return;
            }
            const asset = await uploadLectureImage(courseId, chapterId, file);
            img.setAttribute('src', asset.url);
            converted += 1;
          } else if (/^https?:\/\//i.test(src)) {
            const asset = await importLectureImageFromUrl(courseId, chapterId, src);
            img.setAttribute('src', asset.url);
            converted += 1;
          }
        } catch {
          failed += 1;
        } finally {
          img.removeAttribute('data-converting');
          setConvertingImages((prev) => Math.max(0, prev - 1));
        }
      }),
    );

    syncFromEditor();

    if (converted > 0) {
      notify(
        failed > 0
          ? `Đã chuyển đổi ${converted} ảnh sang lưu trữ bài giảng (${failed} ảnh trang nguồn chặn tải).`
          : `Đã tự động chuyển đổi ${converted} ảnh từ nội dung dán.`,
      );
    } else if (failed > 0) {
      setSaveError(
        'Một số ảnh từ trang nguồn chặn tải tự động. Bạn có thể chụp/lưu ảnh rồi dán hoặc chèn trực tiếp từ máy.',
      );
    }
  }, [courseId, chapterId, notify, syncFromEditor]);

  function handlePaste(event: ClipboardEvent<HTMLDivElement>) {
    const clipboard = event.clipboardData;
    if (!clipboard) return;

    // 1. Ưu tiên ảnh dán trực tiếp (ảnh chụp màn hình / Copy Image)
    const directImageFiles: File[] = [];
    for (const item of Array.from(clipboard.items)) {
      if (item.kind === 'file' && item.type.startsWith('image/')) {
        const file = item.getAsFile();
        if (file) directImageFiles.push(file);
      }
    }

    const html = clipboard.getData('text/html');
    const plain = clipboard.getData('text/plain');

    if (directImageFiles.length > 0 && !html) {
      event.preventDefault();
      void uploadAndInsertFiles(directImageFiles);
      return;
    }

    // 2. Dán nội dung giàu định dạng (từ trang web khác, Google Docs, Word...)
    if (html && html.trim()) {
      event.preventDefault();
      const cleaned = sanitizeLectureHtml(html);
      if (cleaned) {
        insertHtmlAtSelection(cleaned);
        void convertExternalImagesInEditor();
      } else if (plain) {
        runCommand('insertText', plain);
      }
      return;
    }

    // 3. Nếu người dùng dán trực tiếp 1 đường dẫn ảnh https://...
    if (plain && /^https?:\/\/\S+\.(png|jpe?g|webp|gif)(\?\S*)?$/i.test(plain.trim())) {
      event.preventDefault();
      const imgUrl = plain.trim();
      insertHtmlAtSelection(`<p><img src="${imgUrl}" alt="Ảnh bài giảng" /></p>`);
      void convertExternalImagesInEditor();
    }
  }

  function handleFileInputChange(event: ChangeEvent<HTMLInputElement>) {
    const files = event.target.files ? Array.from(event.target.files) : [];
    event.target.value = '';
    if (files.length > 0) {
      void uploadAndInsertFiles(files);
    }
  }

  const applyExtractedHtml = useCallback(
    (extraction: LectureDocumentExtraction, mode: 'append' | 'replace') => {
      const editor = editorRef.current;
      if (!editor) return;
      const safeHtml = sanitizeLectureHtml(extraction.extractedHtml);
      if (mode === 'replace') {
        editor.innerHTML = safeHtml;
      } else {
        const existing = editor.innerHTML.trim();
        editor.innerHTML = existing ? `${existing}<hr />${safeHtml}` : safeHtml;
      }
      syncFromEditor();
      setPendingExtraction(null);
      notify(
        mode === 'replace'
          ? `Đã thay thế bài giảng bằng nội dung từ ${extraction.fileName}.`
          : `Đã chèn nội dung từ ${extraction.fileName} vào bài giảng.`,
      );
    },
    [notify, syncFromEditor],
  );

  const handleExtractDocumentFile = useCallback(
    async (file: File) => {
      if (!courseId || !chapterId || extractingDoc) return;
      setSaveError(null);
      setExtractionWarning(null);
      setPendingExtraction(null);

      if (!isSupportedDocumentFile(file)) {
        setSaveError('Chỉ hỗ trợ tải tệp định dạng PDF, DOCX hoặc TXT (tối đa 10 MB).');
        return;
      }
      if (file.size > MAX_DOCUMENT_BYTES) {
        setSaveError(`Tệp "${file.name}" vượt quá giới hạn 10 MB.`);
        return;
      }

      setExtractingDoc(true);
      try {
        const result = await extractLectureDocument(courseId, chapterId, file);
        if (result.warning) {
          setExtractionWarning(result.warning);
        }

        if (!result.extractedHtml) {
          if (!result.warning) {
            setExtractionWarning(
              `Không tìm thấy văn bản trong "${result.fileName}". Bạn có thể dán trực tiếp nội dung vào trình soạn thảo.`,
            );
          }
          return;
        }

        const currentStats = extractLectureStats(editorRef.current?.innerHTML ?? '');
        if (!currentStats.hasContent) {
          applyExtractedHtml(result, 'replace');
        } else {
          setPendingExtraction(result);
        }
      } catch (err) {
        setSaveError(
          err instanceof ApiError
            ? err.message
            : `Không thể trích xuất nội dung từ "${file.name}". Vui lòng thử lại.`,
        );
      } finally {
        setExtractingDoc(false);
      }
    },
    [courseId, chapterId, extractingDoc, applyExtractedHtml],
  );

  function handleDocInputChange(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    event.target.value = '';
    if (file) {
      void handleExtractDocumentFile(file);
    }
  }

  function handleDrop(event: DragEvent<HTMLDivElement>) {
    setIsDragOver(false);
    if (saving) {
      event.preventDefault();
      return;
    }
    const files = event.dataTransfer?.files ? Array.from(event.dataTransfer.files) : [];
    if (files.length === 0) {
      // Never let the browser insert arbitrary rich markup directly into contentEditable.
      event.preventDefault();
      const html = sanitizeLectureHtml(event.dataTransfer.getData('text/html'));
      if (html) {
        insertHtmlAtSelection(html);
        void convertExternalImagesInEditor();
      } else {
        runCommand('insertText', event.dataTransfer.getData('text/plain'));
      }
      return;
    }
    event.preventDefault();

    const docFile = files.find(isSupportedDocumentFile);
    if (docFile) {
      event.preventDefault();
      void handleExtractDocumentFile(docFile);
      return;
    }

    const imageFiles = files.filter((f) => f.type.startsWith('image/'));
    if (imageFiles.length > 0) {
      event.preventDefault();
      void uploadAndInsertFiles(imageFiles);
    }
  }

  const backPath = courseId ? `/courses/${courseId}${lecture ? `?session=${lecture.sessionId}` : ''}` : '/courses';

  return (
    <div className="section-stack lecture-page-stack">
      <LectureExitDialog
        dirty={isDirty || busy || pendingExtraction !== null}
        canSave={!!canSave && !busy && !isOverLimit && !pendingExtraction}
        saving={saving || autoSaving}
        onSave={handleSave}
      />
      <div className="lecture-page-header">
        <div className="lecture-page-header-left">
          <button
            type="button"
            className="btn btn-secondary btn-sm"
            onClick={() => navigate(backPath)}
          >
            <ArrowLeft size={15} />
            <span>Quay lại môn học</span>
          </button>

          {lecture ? (
            <div className="lecture-page-title-block">
              <div className="panel-eyebrow">
                <Link to={backPath} className="lecture-breadcrumb-link">
                  {lecture.courseName}
                </Link> / {lecture.sessionName}
              </div>
              <h1 className="lecture-page-title">{lecture.name}</h1>
            </div>
          ) : null}
        </div>

        <div className="lecture-page-header-right">
          {extractingDoc ? (
            <span className="pill pill-blue">
              <span className="spinner spinner-sm" aria-hidden="true" />
              <span>Đang trích xuất tài liệu...</span>
            </span>
          ) : convertingImages > 0 ? (
            <span className="pill pill-blue">
              <span className="spinner spinner-sm" aria-hidden="true" />
              <span>Đang chuyển đổi {convertingImages} ảnh...</span>
            </span>
          ) : saving || autoSaving ? (
            <span className="pill pill-blue" role="status">Đang lưu…</span>
          ) : conflict ? (
            <span className="pill pill-neutral" role="alert">Xung đột phiên bản</span>
          ) : isDirty ? (
            <span className="pill pill-blue">Có thay đổi chưa lưu</span>
          ) : stats.hasContent || lecture?.autoSaved ? (
            <span className="pill pill-green" role="status">
              <Check size={13} />
              <span>Đã lưu</span>
            </span>
          ) : (
            <span className="pill pill-neutral">
              <FileText size={13} />
              <span>Chưa có nội dung</span>
            </span>
          )}

          {lecture?.hasLecture && !isDirty && !busy && (
            <Link className="btn btn-ai btn-sm" to={`/create-quiz?courseId=${courseId}&chapterId=${chapterId}`}>
              Tạo đề AI
            </Link>
          )}
          <button
            type="button"
            className="btn btn-primary"
            onClick={() => void handleSave()}
            disabled={busy || loading || isOverLimit || !canSave}
          >
            {saving ? (
              <>
                <span className="spinner spinner-sm spinner-light" aria-hidden="true" />
                <span>Đang lưu...</span>
              </>
            ) : (
              <>
                <Save size={16} />
                <span>Lưu bài giảng</span>
              </>
            )}
          </button>
        </div>
      </div>

      {loading ? (
        <LoadingState label="Đang tải trình soạn thảo bài giảng..." />
      ) : loadError ? (
        <ErrorAlert
          message={loadError}
          action={
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              onClick={() => void loadLecture()}
            >
              <RefreshCw size={14} />
              <span>Thử lại</span>
            </button>
          }
        />
      ) : (
        <div className="lecture-editor-card">
          {(conflict || autoError) && (
            <div className="lecture-error-wrap"><ErrorAlert message={conflict || autoError} /></div>
          )}
          {saveError ? (
            <div className="lecture-error-wrap">
              <ErrorAlert message={saveError} />
            </div>
          ) : null}

          {extractionWarning ? (
            <div className="lecture-error-wrap">
              <WarningAlert message={extractionWarning} />
            </div>
          ) : null}

          {pendingExtraction ? (
            <div className="lecture-extract-banner">
              <div className="lecture-extract-copy">
                <strong>
                  Đã trích xuất từ {pendingExtraction.fileName} ({pendingExtraction.fileType}
                  {pendingExtraction.pageCount ? ` • ${pendingExtraction.pageCount} trang` : ''}):
                </strong>{' '}
                {pendingExtraction.wordCount.toLocaleString('vi-VN')} từ (
                {pendingExtraction.charCount.toLocaleString('vi-VN')} ký tự). Bài giảng đang có nội
                dung sẵn, bạn muốn chèn thêm hay thay thế?
              </div>
              <div className="lecture-extract-actions">
                <button
                  type="button"
                  className="btn btn-primary btn-sm"
                  onClick={() => applyExtractedHtml(pendingExtraction, 'append')}
                >
                  Chèn vào cuối
                </button>
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={() => applyExtractedHtml(pendingExtraction, 'replace')}
                >
                  Thay thế toàn bộ
                </button>
                <button
                  type="button"
                  className="btn btn-ghost btn-sm"
                  onClick={() => setPendingExtraction(null)}
                >
                  Bỏ qua
                </button>
              </div>
            </div>
          ) : null}

          {/* Thanh công cụ chỉnh sửa bài giảng */}
          <div
            className="lecture-toolbar"
            role="toolbar"
            aria-label="Thanh công cụ định dạng bài giảng"
          >
            <div className="lecture-toolbar-group">
              <select
                className="lecture-toolbar-select"
                aria-label="Kiểu tiêu đề"
                defaultValue="P"
                onChange={(e) => {
                  runCommand('formatBlock', e.target.value);
                  e.target.value = 'P';
                }}
                title="Kiểu đoạn / Tiêu đề"
              >
                <option value="P">Văn bản thường</option>
                <option value="H1">Tiêu đề lớn (H1)</option>
                <option value="H2">Tiêu đề vừa (H2)</option>
                <option value="H3">Tiêu đề nhỏ (H3)</option>
                <option value="BLOCKQUOTE">Trích dẫn</option>
              </select>

              <select
                className="lecture-toolbar-select"
                aria-label="Cỡ chữ"
                defaultValue="3"
                onChange={(e) => {
                  runCommand('fontSize', e.target.value);
                }}
                title="Cỡ chữ"
              >
                <option value="2">Cỡ chữ: Nhỏ</option>
                <option value="3">Cỡ chữ: Chuẩn</option>
                <option value="4">Cỡ chữ: Vừa</option>
                <option value="5">Cỡ chữ: Lớn</option>
                <option value="6">Cỡ chữ: Rất lớn</option>
              </select>
            </div>

            <div className="lecture-toolbar-divider" aria-hidden="true" />

            <div className="lecture-toolbar-group">
              <button
                type="button"
                className="lecture-tool-btn"
                onMouseDown={(e) => e.preventDefault()}
                onClick={() => runCommand('bold')}
                title="Tô đậm (Ctrl+B)"
                aria-label="Tô đậm"
              >
                <Bold size={16} />
              </button>
              <button
                type="button"
                className="lecture-tool-btn"
                onMouseDown={(e) => e.preventDefault()}
                onClick={() => runCommand('italic')}
                title="In nghiêng (Ctrl+I)"
                aria-label="In nghiêng"
              >
                <Italic size={16} />
              </button>
              <button
                type="button"
                className="lecture-tool-btn"
                onMouseDown={(e) => e.preventDefault()}
                onClick={() => runCommand('underline')}
                title="Gạch chân (Ctrl+U)"
                aria-label="Gạch chân"
              >
                <Underline size={16} />
              </button>
              <button
                type="button"
                className="lecture-tool-btn"
                onMouseDown={(e) => e.preventDefault()}
                onClick={() => runCommand('strikeThrough')}
                title="Gạch ngang"
                aria-label="Gạch ngang"
              >
                <Strikethrough size={16} />
              </button>
              <button
                type="button"
                className="lecture-tool-btn"
                onMouseDown={(e) => e.preventDefault()}
                onClick={() => {
                  const selected = window.getSelection()?.toString();
                  if (selected) {
                    const escaped = selected
                      .replace(/&/g, '&amp;')
                      .replace(/</g, '&lt;')
                      .replace(/>/g, '&gt;');
                    insertHtmlAtSelection(`<code>${escaped}</code>`);
                  }
                }}
                title="Định dạng mã nguồn (Code)"
                aria-label="Định dạng mã nguồn"
              >
                <Code size={16} />
              </button>
            </div>

            <div className="lecture-toolbar-divider" aria-hidden="true" />

            <div className="lecture-toolbar-group" aria-label="Màu chữ">
              {TEXT_COLORS.map((swatch) => (
                <button
                  key={swatch.value}
                  type="button"
                  className="lecture-color-dot"
                  style={{ backgroundColor: swatch.value }}
                  onMouseDown={(e) => e.preventDefault()}
                  onClick={() => runCommand('foreColor', swatch.value)}
                  title={`Màu chữ: ${swatch.label}`}
                  aria-label={`Màu chữ ${swatch.label}`}
                />
              ))}
            </div>

            <div className="lecture-toolbar-divider" aria-hidden="true" />

            <div className="lecture-toolbar-group" aria-label="Tô sáng">
              <span className="lecture-tool-icon-label" title="Tô sáng (Highlight)">
                <Highlighter size={14} />
              </span>
              {HIGHLIGHT_COLORS.map((swatch) => (
                <button
                  key={swatch.value}
                  type="button"
                  className={`lecture-color-dot${swatch.value === 'transparent' ? ' is-clear' : ''}`}
                  style={{
                    backgroundColor: swatch.value === 'transparent' ? '#ffffff' : swatch.value,
                  }}
                  onMouseDown={(e) => e.preventDefault()}
                  onClick={() => runCommand('hiliteColor', swatch.value)}
                  title={`Tô sáng: ${swatch.label}`}
                  aria-label={`Tô sáng ${swatch.label}`}
                />
              ))}
            </div>

            <div className="lecture-toolbar-divider" aria-hidden="true" />

            <div className="lecture-toolbar-group">
              <button
                type="button"
                className="lecture-tool-btn"
                onMouseDown={(e) => e.preventDefault()}
                onClick={() => runCommand('insertUnorderedList')}
                title="Danh sách dấu chấm"
                aria-label="Danh sách dấu chấm"
              >
                <List size={16} />
              </button>
              <button
                type="button"
                className="lecture-tool-btn"
                onMouseDown={(e) => e.preventDefault()}
                onClick={() => runCommand('insertOrderedList')}
                title="Danh sách đánh số"
                aria-label="Danh sách đánh số"
              >
                <ListOrdered size={16} />
              </button>
              <button
                type="button"
                className="lecture-tool-btn"
                onMouseDown={(e) => e.preventDefault()}
                onClick={() => runCommand('formatBlock', 'BLOCKQUOTE')}
                title="Trích dẫn"
                aria-label="Trích dẫn"
              >
                <Quote size={16} />
              </button>
              <button
                type="button"
                className="lecture-tool-btn"
                onMouseDown={(e) => e.preventDefault()}
                onClick={() => runCommand('justifyLeft')}
                title="Căn trái"
                aria-label="Căn trái"
              >
                <AlignLeft size={16} />
              </button>
              <button
                type="button"
                className="lecture-tool-btn"
                onMouseDown={(e) => e.preventDefault()}
                onClick={() => runCommand('justifyCenter')}
                title="Căn giữa"
                aria-label="Căn giữa"
              >
                <AlignCenter size={16} />
              </button>
              <button
                type="button"
                className="lecture-tool-btn"
                onMouseDown={(e) => e.preventDefault()}
                onClick={() => runCommand('justifyRight')}
                title="Căn phải"
                aria-label="Căn phải"
              >
                <AlignRight size={16} />
              </button>
            </div>

            <div className="lecture-toolbar-divider" aria-hidden="true" />

            <div className="lecture-toolbar-group">
              <input
                ref={docInputRef}
                type="file"
                accept=".pdf,.docx,.txt,.md,application/pdf,application/vnd.openxmlformats-officedocument.wordprocessingml.document,text/plain"
                hidden
                onChange={handleDocInputChange}
              />
              <button
                type="button"
                className="lecture-tool-btn lecture-tool-btn-labeled"
                onMouseDown={(e) => e.preventDefault()}
                onClick={() => docInputRef.current?.click()}
                disabled={extractingDoc || saving}
                title="Tải tệp bài giảng PDF, DOCX hoặc TXT (tối đa 10 MB) để trích xuất văn bản"
              >
                <FileUp size={16} />
                <span>{extractingDoc ? 'Đang trích xuất...' : 'Tải PDF/DOCX/TXT'}</span>
              </button>
              <input
                ref={fileInputRef}
                type="file"
                accept="image/png,image/jpeg,image/webp,image/gif"
                multiple
                hidden
                onChange={handleFileInputChange}
              />
              <button
                type="button"
                className="lecture-tool-btn lecture-tool-btn-labeled"
                onMouseDown={(e) => e.preventDefault()}
                onClick={() => fileInputRef.current?.click()}
                disabled={busy}
                title="Chèn ảnh từ máy tính (PNG, JPG, WebP, GIF ≤ 5 MB)"
              >
                <ImagePlus size={16} />
                <span>Chèn ảnh</span>
              </button>
              <button
                type="button"
                className="lecture-tool-btn"
                onMouseDown={(e) => e.preventDefault()}
                onClick={() => runCommand('removeFormat')}
                title="Xóa định dạng vùng chọn"
                aria-label="Xóa định dạng"
              >
                <Eraser size={16} />
              </button>
              <button
                type="button"
                className="lecture-tool-btn"
                onMouseDown={(e) => e.preventDefault()}
                onClick={() => runCommand('undo')}
                title="Hoàn tác (Ctrl+Z)"
                aria-label="Hoàn tác"
              >
                <Undo2 size={16} />
              </button>
              <button
                type="button"
                className="lecture-tool-btn"
                onMouseDown={(e) => e.preventDefault()}
                onClick={() => runCommand('redo')}
                title="Làm lại (Ctrl+Y)"
                aria-label="Làm lại"
              >
                <Redo2 size={16} />
              </button>
            </div>
          </div>

          {/* Vùng soạn thảo bài giảng */}
          <div
            className={`lecture-editor-wrap${isDragOver ? ' is-drag-over' : ''}`}
            onDragOver={(e) => {
              e.preventDefault();
              setIsDragOver(true);
            }}
            onDragLeave={() => setIsDragOver(false)}
            onDrop={handleDrop}
          >
            <div
              ref={editorRef}
              className="lecture-editor-surface"
              contentEditable={!saving}
              suppressContentEditableWarning
              role="textbox"
              aria-multiline="true"
              aria-label="Nội dung bài giảng"
              data-placeholder="Bắt đầu soạn bài giảng hoặc copy–paste trực tiếp từ trang web khác / ảnh chụp màn hình (hệ thống sẽ tự giữ định dạng và chuyển đổi ảnh về bài giảng)..."
              onInput={syncFromEditor}
              onPaste={handlePaste}
            />
          </div>

          <div className="lecture-editor-footer">
            <span className="field-hint">
              Mẹo: Kéo–thả tệp PDF/DOCX/TXT (≤ 10 MB), copy–paste từ trang web khác hoặc dán ảnh
              chụp màn hình • Nhấn <strong>Ctrl+S</strong> để lưu nhanh.
            </span>
            <div className="lecture-footer-stats">
              {formattedUpdatedAt ? (
                <span className="lecture-updated-at">Cập nhật: {formattedUpdatedAt}</span>
              ) : null}
              <span className={`lecture-counter${isOverLimit ? ' is-over' : ''}`}>
                {stats.wordCount.toLocaleString('vi-VN')} từ •{' '}
                {stats.charCount.toLocaleString('vi-VN')} ký tự •{' '}
                {stats.imageCount} ảnh
              </span>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
