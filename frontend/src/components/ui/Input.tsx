import { forwardRef, type InputHTMLAttributes } from 'react'

interface InputProps extends InputHTMLAttributes<HTMLInputElement> {
  label?: string
  error?: string
  hint?: string
}

export const Input = forwardRef<HTMLInputElement, InputProps>(function Input(
  { label, error, hint, className = '', id, ...rest },
  ref,
) {
  const inputId = id ?? rest.name
  return (
    <label className={`flex flex-col gap-1.5 text-sm ${className}`} htmlFor={inputId}>
      {label && <span className="font-medium text-neutral-700">{label}</span>}
      <input
        ref={ref}
        id={inputId}
        className={`h-10 w-full rounded-md border bg-white px-3 text-sm text-neutral-800 placeholder:text-neutral-400 focus:outline-none focus:ring-2 focus:ring-primary-200 disabled:bg-neutral-100 disabled:text-neutral-500 [appearance:textfield] [&::-webkit-inner-spin-button]:m-0 [&::-webkit-inner-spin-button]:appearance-none [&::-webkit-outer-spin-button]:m-0 [&::-webkit-outer-spin-button]:appearance-none ${
          error ? 'border-danger-500' : 'border-neutral-300'
        }`}
        {...rest}
      />
      {hint && !error && <span className="text-xs text-neutral-500">{hint}</span>}
      {error && <span className="text-xs text-danger-600">{error}</span>}
    </label>
  )
})
