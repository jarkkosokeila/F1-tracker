/**
 * Builds a projector from circuit-metric data coordinates to SVG user units.
 *
 * @param {{minX:number,minY:number,maxX:number,maxY:number}} dataBBox
 * @param {{x:number,y:number,width:number,height:number}} svgBBox
 * @param {{rotationQuarterTurns:number,flipX:boolean,flipY:boolean}} calibration
 * @returns {{project: (x:number, y:number) => [number, number]}}
 */
export function computeProjector(dataBBox, svgBBox, calibration) {
  const cx = (dataBBox.minX + dataBBox.maxX) / 2;
  const cy = (dataBBox.minY + dataBBox.maxY) / 2;
  const dataW = dataBBox.maxX - dataBBox.minX;
  const dataH = dataBBox.maxY - dataBBox.minY;

  const r = ((calibration.rotationQuarterTurns % 4) + 4) % 4;
  const swap = r % 2 === 1;
  const effW = swap ? dataH : dataW;
  const effH = swap ? dataW : dataH;

  const scale = Math.min(svgBBox.width / effW, svgBBox.height / effH);
  const svgCx = svgBBox.x + svgBBox.width / 2;
  const svgCy = svgBBox.y + svgBBox.height / 2;

  return {
    project(x, y) {
      let dx = x - cx;
      let dy = y - cy;
      if (calibration.flipX) dx = -dx;
      if (calibration.flipY) dy = -dy;
      for (let i = 0; i < r; i++) {
        const nx = -dy;
        const ny = dx;
        dx = nx;
        dy = ny;
      }
      // SVG y-axis points down, so negate dy to keep "up" as up.
      return [svgCx + scale * dx, svgCy - scale * dy];
    },
  };
}
