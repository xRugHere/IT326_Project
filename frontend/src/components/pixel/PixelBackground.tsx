import { useEffect, useState } from 'react'
import type { CSSProperties } from 'react'
import tile from '../../assets/images/bitfit-background.png'

// ===== change these to adjust the scrolling background =====
const BACKGROUND = {
  directionX: 1, // -1 left, 0 none, 1 right
  directionY: -1, // -1 up, 0 none, 1 down
  pixelsPerSecond: 17, // speed in screen pixels per second, keep it low so it drifts slowly
  scale: 4, // how many screen pixels each image pixel takes up
  opacity: .15, // 0 is invisible, 1 is solid black letters
}
// ===========================================================

const greatestCommonDivisor = (a: number, b: number): number => (b === 0 ? a : greatestCommonDivisor(b, a % b))

// repeating pixel art pattern that slowly drifts behind the whole site.
// each loop moves a whole number of tiles across and down, so the end lines up with the start and it never jumps.
// it moves 1 screen pixel at a time so the art stays sharp. any repeating image works, the tile size comes from the image
function PixelBackground() {
  const [tileSize, setTileSize] = useState<{ width: number; height: number } | null>(null)

  useEffect(() => {
    const image = new Image()
    image.onload = () => setTileSize({ width: image.naturalWidth, height: image.naturalHeight })
    image.src = tile
  }, [])

  if (!tileSize) return null

  const { directionX, directionY, pixelsPerSecond, scale, opacity } = BACKGROUND
  const width = tileSize.width * scale
  const height = tileSize.height * scale
  // smallest distance that's a whole number of tiles both ways
  const loop = (width * height) / greatestCommonDivisor(width, height)

  const style = {
    '--bg-loop': `${loop}px`,
    '--bg-direction-x': directionX,
    '--bg-direction-y': directionY,
    backgroundImage: `url(${tile})`,
    backgroundSize: `${width}px ${height}px`,
    opacity,
    animationDuration: `${loop / pixelsPerSecond}s`,
    animationTimingFunction: `steps(${loop})`,
  } as CSSProperties

  return <div className="pixel-background" style={style} aria-hidden="true" />
}

export default PixelBackground
