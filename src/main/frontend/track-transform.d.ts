export interface DataBBox {
  minX: number;
  minY: number;
  maxX: number;
  maxY: number;
}

export interface SvgBBox {
  x: number;
  y: number;
  width: number;
  height: number;
}

export interface Calibration {
  rotationQuarterTurns: number;
  flipX: boolean;
  flipY: boolean;
}

export interface Projector {
  project(x: number, y: number): [number, number];
}

export function computeProjector(
  dataBBox: DataBBox,
  svgBBox: SvgBBox,
  calibration: Calibration
): Projector;
