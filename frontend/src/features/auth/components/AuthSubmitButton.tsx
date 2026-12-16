import GlareHover from '../../../shared/components/GlareHover';

interface AuthSubmitButtonProps {
  label: string;
  loadingLabel: string;
  loading: boolean;
  disabled?: boolean;
}

/**
 * Nút submit chính cho các màn xác thực, bọc hiệu ứng ánh lướt GlareHover của React Bits.
 */
export function AuthSubmitButton({
  label,
  loadingLabel,
  loading,
  disabled = false,
}: AuthSubmitButtonProps) {
  return (
    <div className="auth-submit-wrap">
      <GlareHover
        width="100%"
        height="auto"
        background="transparent"
        borderRadius="10px"
        borderColor="transparent"
        glareColor="#ffffff"
        glareOpacity={0.34}
        glareAngle={-30}
        glareSize={38}
        variant="sheen"
        transitionDuration={620}
        intro
        className="auth-glare-wrap"
      >
        <button
          type="submit"
          className="btn btn-primary btn-full auth-submit-btn"
          disabled={disabled}
        >
          {loading ? (
            <>
              <span className="spinner spinner-sm spinner-light" aria-hidden="true" />
              <span>{loadingLabel}</span>
            </>
          ) : (
            <span>{label}</span>
          )}
        </button>
      </GlareHover>
    </div>
  );
}
