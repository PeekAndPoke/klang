/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments

import io.peekandpoke.klang.workshop.threejs.CompiledShader
import io.peekandpoke.klang.workshop.threejs.onBeforeCompile
import io.peekandpoke.kraft.addons.threejs.js.MeshStandardMaterial

// The signs of use on the instruments and the drummer's plinth (the maintainer, 2026-12-29: "I think we do not need
// much, but probably need to work on engravings or signs of use"): drawn by the shader on the surface where it lies,
// never modelled, in a few large patches. A fine pattern flickers as the camera moves, so a patch that gets smaller
// than some pixels turns to its even middle.
//
// Cost: `klWear` is eight looks at a hash without a sine, only on the pixels of the thing that wears it.

/**
 * `klWear(p, size)`: how worn the place `p` is, 0 to 1, in soft patches of about [size] (both in the thing's own
 * measure); 0.5 everywhere once a patch is only a few pixels large.
 */
internal val WEAR_GLSL: String = """
float klWearHash(vec3 p) {
  p = fract(p * 0.3183099 + 0.1) * 17.0;
  return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
}
float klWear(vec3 p, float size) {
  vec3 q = p / size;
  vec3 w = fwidth(q);
  vec3 i = floor(q);
  vec3 f = q - i;
  f = f * f * (3.0 - 2.0 * f);
  float n = mix(
    mix(mix(klWearHash(i), klWearHash(i + vec3(1.0, 0.0, 0.0)), f.x),
      mix(klWearHash(i + vec3(0.0, 1.0, 0.0)), klWearHash(i + vec3(1.0, 1.0, 0.0)), f.x), f.y),
    mix(mix(klWearHash(i + vec3(0.0, 0.0, 1.0)), klWearHash(i + vec3(1.0, 0.0, 1.0)), f.x),
      mix(klWearHash(i + vec3(0.0, 1.0, 1.0)), klWearHash(i + vec3(1.0, 1.0, 1.0)), f.x), f.y), f.z);
  return mix(n, 0.5, clamp((max(w.x, max(w.y, w.z)) - 0.25) * 2.0, 0.0, 1.0));
}
"""

/**
 * Works this material's surface by [work], GLSL that may change `klColor`, `klRough` and `klMetal` from what the
 * material has, knowing `p`, the place in the mesh's own space, and `n`, which way its face looks there. [functions]:
 * what it calls beyond [WEAR_GLSL]. [place]: the GLSL for `p` in the vertex shader. [key] names the program.
 */
internal fun MeshStandardMaterial.worked(key: String, work: String, functions: String = "", place: String = "position") {
    onBeforeCompile("worked-$key") { shader: CompiledShader ->
        shader.vertexShader = shader.vertexShader
            .replaceFirst("#include <common>", "#include <common>\nvarying vec3 vKlAt;\nvarying vec3 vKlLook;")
            .replaceFirst("#include <begin_vertex>", "#include <begin_vertex>\nvKlAt = $place;\nvKlLook = normal;")
        shader.fragmentShader = shader.fragmentShader
            .replaceFirst("#include <common>", "#include <common>\nvarying vec3 vKlAt;\nvarying vec3 vKlLook;\n$WEAR_GLSL\n$functions")
            .replaceFirst(
                "#include <color_fragment>",
                "#include <color_fragment>\nvec3 klColor = diffuseColor.rgb;\nfloat klRough = roughness;\nfloat klMetal = metalness;\n" +
                    "{\nvec3 p = vKlAt;\nvec3 n = normalize(vKlLook);\n$work\n}\ndiffuseColor.rgb = klColor;",
            )
            .replaceFirst("#include <roughnessmap_fragment>", "float roughnessFactor = klRough;")
            .replaceFirst("#include <metalnessmap_fragment>", "float metalnessFactor = klMetal;")
    }
}
