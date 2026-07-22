import { forwardRef, type ButtonHTMLAttributes } from 'react'
import { Loader2 } from 'lucide-react'

type Variant = 'primary' | 'secondary' | 'outline' | 'ghost' | 'danger'
type Size = 'sm' | 'md' | 'lg'

interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: Variant
  size?: Size
  loading?: boolean
}

const variantClasses: Record<Variant, string> = {
  primary: 'bg-primary-500 text-white hover:bg-primary-600 shadow-sm disabled:bg-primary-300',
  secondary: 'bg-neutral-100 text-neutral-800 hover:bg-neutral-200 disabled:opacity-50',
  outline: 'border border-neutral-300 text-neutral-700 hover:bg-neutral-50 disabled:opacity-50 bg-white',
  ghost: 'text-neutral-600 hover:bg-neutral-100 disabled:opacity-50',
  danger: 'bg-danger-500 text-white hover:bg-danger-600 shadow-sm disabled:bg-danger-300',
}

const sizeClasses: Record<Size, string> = {
  sm: 'h-8 px-3 text-sm gap-1.5',
  md: 'h-10 px-4 text-sm gap-2',
  lg: 'h-12 px-5 text-base gap-2',
}

/** Botón base del sistema de diseño. Radio chico, nunca píldora/óvalo. */
export const Button = forwardRef<HTMLButtonElement, ButtonProps>(function Button(
  { variant = 'primary', size = 'md', loading = false, disabled, className = '', children, ...rest },
  ref,
) {
  return (
    <button
      ref={ref}
      disabled={disabled || loading}
      className={`inline-flex items-center justify-center rounded-md font-medium transition-colors disabled:cursor-not-allowed ${variantClasses[variant]} ${sizeClasses[size]} ${className}`}
      {...rest}
    >
      {loading && <Loader2 className="animate-spin" size={16} />}
      {children}
    </button>
  )
})
