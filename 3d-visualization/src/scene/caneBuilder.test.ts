import assert from 'node:assert/strict';
import test from 'node:test';
import * as THREE from 'three';
import { buildArgusCane, poseAssembly } from './caneBuilder';
import type { ProceduralTextureSet } from './textures';

const bounds = (item: THREE.Object3D) => new THREE.Box3().setFromObject(item, true);
const mm = (value: number) => Math.round(value * 1000);

for (const production of [true, false]) {
  const variant = production ? 'series concept' : 'prototype';
  const texture = new THREE.Texture();
  const rig = buildArgusCane(new Proxy({} as ProceduralTextureSet, { get: () => texture }), production);
  const node = (name: string) => {
    const part = rig.root.getObjectByName(name);
    assert.ok(part, name);
    return part;
  };

  test(variant + ' / body, service access and component placement', () => {
    assert.equal(!!rig.root.getObjectByName('USB-C'), production);
    assert.equal(rig.shaftMaterials.some(mat => mat.color.getHex() === 0xe33330), production);
    // Omit the soft studio shadow, which extends past both ends of the cane.
    const physical = new THREE.Box3();
    for (const child of rig.tiltPivot.children) {
      if (child !== rig.shadow) physical.union(bounds(child));
    }
    assert.equal(mm(physical.max.y - physical.min.y), 1201);
    const shield = rig.componentGroups['battery-shield'];
    assert.ok(bounds(node('shaft')).max.y < bounds(shield.children[0]).min.y);
    for (const name of ['N', 'M']) {
      const pcb = node(name).children[0];
      const size = bounds(pcb).getSize(new THREE.Vector3());
      assert.deepEqual([mm(size.x), mm(size.y)], [40, 60]);
      assert.ok(bounds(node('enclosure')).containsBox(bounds(pcb)));
    }
    const parts = rig.componentGroups;
    assert.equal(parts['arduino-nano'].parent, node('N'));
    const modules = [parts.mpu6050, parts['hc05-bt'], parts['power-board']];
    for (const [i, module] of modules.entries()) {
      assert.equal(module.parent, node('M'));
      for (const other of modules.slice(i + 1)) {
        assert.ok(!bounds(module.children[0]).intersectsBox(bounds(other.children[0])));
      }
    }
    assert.ok(rig.assembledPickTargets.every(obj => obj.userData.componentId));
  });

  test(variant + ' / carrier clearance through disassembly and return', () => {
    const boards = rig.explodableParts.filter(part => part.carrier);
    assert.equal(boards.length, 2);
    const rim = bounds(node('enclosure')).min.z;
    for (let frame = 0; frame <= 100; frame++) {
      poseAssembly(rig.explodableParts, 1 - Math.abs(frame / 50 - 1));
      rig.root.updateMatrixWorld(true);
      const [a, b] = boards.map(part => bounds(part.object.children[0]));
      assert.ok(!a.intersectsBox(b));
      if (frame === 50) {
        for (const pcb of [a, b]) {
          assert.ok(pcb.max.x < bounds(node('enclosure')).min.x);
          assert.ok(pcb.min.x > bounds(node('lid')).max.x);
        }
      }
      for (const { object, basePos } of boards) {
        if (object.position.x !== basePos.x) assert.ok(bounds(object.children[0]).max.z < rim);
        assert.ok(bounds(object.children[0]).min.z > bounds(node('lid')).max.z);
      }
      for (const part of rig.explodableParts) assert.ok(part.object.position.toArray().every(Number.isFinite));
    }
    for (const part of rig.explodableParts) assert.ok(part.object.position.equals(part.basePos));
  });

  test(variant + ' / assembled scene has no visible internal wiring or phone', () => {
    rig.internals.forEach(item => { item.visible = false; });
    rig.componentGroups['phone-clip'].visible = false;
    let meshes = 0;
    rig.root.traverseVisible(obj => {
      if (obj instanceof THREE.Mesh) meshes++;
      assert.ok(!rig.internals.includes(obj));
    });
    assert.ok(meshes < 90, 'assembled meshes: ' + meshes);
    rig.dispose();
    texture.dispose();
  });
}
