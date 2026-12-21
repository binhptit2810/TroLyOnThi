// Chỉ trì hoãn thao tác hủy. Lưu và điều hướng thành công vẫn thực hiện ngay.
export function dismissDialog(dialog: HTMLDialogElement | null, cancel: () => void) {
  if (!dialog?.open || !dialog.animate || matchMedia('(prefers-reduced-motion: reduce)').matches) {
    cancel();
    return;
  }
  if (dialog.inert) return;
  dialog.inert = true;
  const animation = dialog.animate(
    [{ opacity: 1 }, { opacity: 0, translate: '0 6px' }],
    { duration: 150, easing: 'ease-in' },
  );
  const finish = () => {
    dialog.inert = false;
    if (dialog.open) cancel();
  };
  animation.onfinish = animation.oncancel = finish;
}
