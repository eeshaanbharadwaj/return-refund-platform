interface LogoProps {
  /**
   * 'mark'  — compact icon: the R&R wordmark inside a rounded square
   *           (used for sidebar/topbar/login badges).
   * 'wordmark' — the standalone serif R&R lettering on a transparent
   *           background (used where a larger brand mark is wanted).
   */
  variant?: 'mark' | 'wordmark'
  /** Pixel height of the rendered logo. */
  size?: number
  className?: string
}

/**
 * R&R brand logo — a serif "R&R" wordmark with an italic ampersand,
 * recreated as crisp, scalable inline SVG so it stays sharp at any size
 * and needs no image asset. Colors follow the design system.
 */
export function Logo({ variant = 'mark', size = 28, className = '' }: LogoProps) {
  if (variant === 'wordmark') {
    return (
      <svg
        role="img"
        aria-label="R&R"
        height={size}
        viewBox="0 0 120 56"
        fill="none"
        xmlns="http://www.w3.org/2000/svg"
        className={className}
      >
        <text
          x="50%"
          y="50%"
          dominantBaseline="central"
          textAnchor="middle"
          fontFamily="Georgia, 'Times New Roman', 'Playfair Display', serif"
          fontSize="48"
          fontWeight={600}
          letterSpacing="-1"
          fill="currentColor"
        >
          R
          <tspan
            fontStyle="italic"
            fontSize="42"
            dx="-1"
            dy="1"
          >
            &amp;
          </tspan>
          <tspan dx="-1" dy="-1">
            R
          </tspan>
        </text>
      </svg>
    )
  }

  // 'mark' — rounded square badge containing the R&R wordmark.
  return (
    <span
      className={`inline-flex items-center justify-center rounded-md bg-ink-900 text-white ${className}`}
      style={{ height: size, width: size }}
      aria-label="R&R"
      role="img"
    >
      <svg
        height={size * 0.62}
        viewBox="0 0 120 48"
        fill="none"
        xmlns="http://www.w3.org/2000/svg"
        aria-hidden="true"
      >
        <text
          x="50%"
          y="52%"
          dominantBaseline="central"
          textAnchor="middle"
          fontFamily="Georgia, 'Times New Roman', serif"
          fontSize="44"
          fontWeight={600}
          letterSpacing="-1.5"
          fill="currentColor"
        >
          R
          <tspan fontStyle="italic" fontSize="38">
            &amp;
          </tspan>
          R
        </text>
      </svg>
    </span>
  )
}
