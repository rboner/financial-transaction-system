import { useEffect, useRef, type ReactNode } from 'react'

interface DialogProps {
  open: boolean
  title: string
  onClose: () => void
  children: ReactNode
  variant?: 'dialog' | 'drawer'
}

/** Native <dialog>: focus trapping, Escape to close and the backdrop come from the browser. */
export function Dialog({ open, title, onClose, children, variant = 'dialog' }: DialogProps) {
  const ref = useRef<HTMLDialogElement>(null)

  useEffect(() => {
    const dialog = ref.current
    if (!dialog) return
    if (open && !dialog.open) dialog.showModal()
    if (!open && dialog.open) dialog.close()
  }, [open])

  return (
    <dialog
      ref={ref}
      className={variant === 'drawer' ? 'drawer' : undefined}
      aria-label={title}
      onClose={onClose}
      onClick={(event) => {
        if (event.target === ref.current) onClose()
      }}
    >
      {open && (
        <div className={variant === 'drawer' ? undefined : 'dialog'}>
          <div className="dialog-header">
            <h2>{title}</h2>
            <button type="button" className="close-button" aria-label="Kapat" onClick={onClose}>
              ×
            </button>
          </div>
          <div className="dialog-body">{children}</div>
        </div>
      )}
    </dialog>
  )
}
