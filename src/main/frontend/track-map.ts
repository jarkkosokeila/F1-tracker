import { computeProjector } from './track-transform.js';

interface Point { x: number; y: number; t: number; }
interface Projector { project(x: number, y: number): [number, number]; }

const SVG_NS = 'http://www.w3.org/2000/svg';

class TrackMap extends HTMLElement {
  private root = this.attachShadow({ mode: 'open' });
  private trackPath: SVGPathElement | null = null;
  private dot: SVGCircleElement | null = null;
  private svgBBox: { x: number; y: number; width: number; height: number } | null = null;
  private dataBBox: { minX: number; minY: number; maxX: number; maxY: number } | null = null;
  private calibration = { rotationQuarterTurns: 0, flipX: false, flipY: false };
  private projector: Projector | null = null;

  private points: Point[] = [];
  private speed = 1;
  private raceStartT = 0;           // race-time ms of first point seen
  private wallStart = 0;            // performance.now() at playback start
  private rafId = 0;
  private requestThreshold = Infinity; // race-time ms at which to ask for next batch
  private pendingRequest = false;
  private lastRaceTime = 0;            // most recent race-time seen in tick

  // --- server -> client API ---------------------------------------------

  async loadTrack(svgPath: string, rotation: number, flipX: boolean, flipY: boolean) {
    this.calibration = { rotationQuarterTurns: rotation, flipX, flipY };
    const res = await fetch('/' + svgPath);
    const text = await res.text();
    const doc = new DOMParser().parseFromString(text, 'image/svg+xml');
    const svg = doc.documentElement as unknown as SVGSVGElement;
    this.root.replaceChildren(svg);

    // Main track outline = the path with the largest bounding box.
    const paths = Array.from(svg.querySelectorAll('path'));
    this.trackPath = paths.reduce((best, p) => {
      const a = p.getBBox();
      if (!best) return p;
      const b = best.getBBox();
      return a.width * a.height > b.width * b.height ? p : best;
    }, null as SVGPathElement | null);

    if (this.trackPath) {
      const b = this.trackPath.getBBox();
      this.svgBBox = { x: b.x, y: b.y, width: b.width, height: b.height };
    }

    this.dot = document.createElementNS(SVG_NS, 'circle');
    this.dot.setAttribute('r', '12');
    this.dot.setAttribute('fill', '#1e2a78'); // Red Bull navy
    this.dot.setAttribute('stroke', '#fff');
    this.dot.setAttribute('stroke-width', '3');
    this.dot.style.visibility = 'hidden';
    svg.appendChild(this.dot);

    this.rebuildProjector();
  }

  setDataBounds(minX: number, minY: number, maxX: number, maxY: number) {
    this.dataBBox = { minX, minY, maxX, maxY };
    this.rebuildProjector();
  }

  pushBatch(batchJson: string) {
    const batch = JSON.parse(batchJson) as { until: number; points: Point[] };
    if (batch.points.length) {
      this.points.push(...batch.points);
      this.points.sort((a, b) => a.t - b.t);
    }
    // Pace the next request off the window's end (sent by the server), not the
    // sample density: request ~half a window early. Clamp strictly into the
    // future so an empty or single-sample window can neither stall the handshake
    // nor hot-loop re-requesting.
    const HALF_WINDOW_MS = 30000;
    this.requestThreshold = Math.max(batch.until - HALF_WINDOW_MS, this.lastRaceTime + 1000);
    this.pendingRequest = false;
  }

  startPlayback(speed: number) {
    this.speed = speed;
    if (!this.points.length) return;
    this.raceStartT = this.points[0].t;
    this.wallStart = performance.now();
    cancelAnimationFrame(this.rafId);
    this.tick();
  }

  stop() {
    cancelAnimationFrame(this.rafId);
    this.rafId = 0;
    this.points = [];
    this.requestThreshold = Infinity;
    this.pendingRequest = false;
    if (this.dot) this.dot.style.visibility = 'hidden';
  }

  // --- internals --------------------------------------------------------

  private rebuildProjector() {
    if (this.svgBBox && this.dataBBox) {
      this.projector = computeProjector(this.dataBBox, this.svgBBox, this.calibration);
    }
  }

  private tick = () => {
    const raceTime = this.raceStartT + (performance.now() - this.wallStart) * this.speed;
    this.lastRaceTime = raceTime;

    if (!this.pendingRequest && raceTime >= this.requestThreshold) {
      this.pendingRequest = true;
      // @ts-ignore - $server is injected by Vaadin Flow for @ClientCallable
      this.$server?.requestNextBatch();
    }

    const pos = this.positionAt(raceTime);
    if (pos && this.projector && this.dot) {
      const [sx, sy] = this.projector.project(pos.x, pos.y);
      this.dot.setAttribute('cx', String(sx));
      this.dot.setAttribute('cy', String(sy));
      // Reveal the dot once it has a real position (loadTrack may resolve
      // after startPlayback, since loadTrack awaits a fetch).
      this.dot.style.visibility = 'visible';
    }

    this.rafId = requestAnimationFrame(this.tick);
  };

  /** Linearly interpolated position at a race-time, clamped to known points. */
  private positionAt(t: number): { x: number; y: number } | null {
    const pts = this.points;
    if (!pts.length) return null;
    if (t <= pts[0].t) return pts[0];
    if (t >= pts[pts.length - 1].t) return pts[pts.length - 1];
    // pts is small per batch window; linear scan is fine.
    for (let i = 1; i < pts.length; i++) {
      if (t <= pts[i].t) {
        const a = pts[i - 1];
        const b = pts[i];
        const f = (t - a.t) / (b.t - a.t || 1);
        return { x: a.x + (b.x - a.x) * f, y: a.y + (b.y - a.y) * f };
      }
    }
    return pts[pts.length - 1];
  }
}

customElements.define('track-map', TrackMap);
