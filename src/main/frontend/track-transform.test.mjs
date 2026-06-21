import assert from 'node:assert/strict';
import { computeProjector } from './track-transform.js';

const data = { minX: 0, minY: 0, maxX: 100, maxY: 50 };
const svg = { x: 0, y: 0, width: 200, height: 200 };
const identity = { rotationQuarterTurns: 0, flipX: false, flipY: false };

const p = computeProjector(data, svg, identity);

// scale = min(200/100, 200/50) = 2; svg centre = (100, 100)
assert.deepEqual(p.project(50, 25), [100, 100]); // data centre -> svg centre
assert.deepEqual(p.project(100, 50), [200, 50]); // +50,+25 -> +100 x, -50 y
assert.deepEqual(p.project(0, 0), [0, 150]);     // -50,-25 -> -100 x, +50 y

// flipX mirrors X about the centre
const px = computeProjector(data, svg, { rotationQuarterTurns: 0, flipX: true, flipY: false });
assert.deepEqual(px.project(100, 50), [0, 50]);

console.log('track-transform tests passed');
