import { forwardRef, type TextareaHTMLAttributes } from 'react'

interface TextareaProps extends TextareaHTMLAttributes<HTMLTextAreaElement> {
  label?: string
  error?: string
}

export const Textarea = forwardRef<HTMLTextAreaElement, TextareaProps>(function Textarea(
  { label, error, className = '', id, ...rest },
  ref,
) {
  const areaId = id ?? rest.name
  return (
    <label className="flex flex-col gap-1.5 text-sm" htmlFor={areaId}>
      {label && <span className="font-medium text-neutral-700">{label}</span>}
      <textarea
        ref={ref}
        id={areaId}
        className={`min-h-20 rounded-md border bg-white px-3 py-2 text-sm text-neutral-800 placeholder:text-neutral-400 focus:outline-none focus:ring-2 focus:ring-primary-200 disabled:bg-neutral-100 disabled:text-neutral-500 ${
          error ? 'border-danger-500' : 'border-neutral-300'
        } ${className}`}
        {...rest}
      />
      {error && <span className="text-xs text-danger-600">{error}</span>}
    </label>
  )
})
