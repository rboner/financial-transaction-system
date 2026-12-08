import type { ComponentType, SVGProps } from 'react'
import { SvgIcon, type SvgIconProps } from '@mui/material'

export type MaterialSymbol = ComponentType<SVGProps<SVGSVGElement>>

interface IconProps extends SvgIconProps {
  symbol: MaterialSymbol
}

/** Renders a local material-symbols SVG through MUI's SvgIcon, so size and color follow the theme. */
export function Icon({ symbol, ...props }: IconProps) {
  return <SvgIcon component={symbol} inheritViewBox {...props} />
}
