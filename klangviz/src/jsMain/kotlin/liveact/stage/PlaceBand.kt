/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.theatre.NightSky
import io.peekandpoke.klang.viz.liveact.theatre.Sky
import io.peekandpoke.klang.viz.liveact.toFixed
import io.peekandpoke.klang.workshop.threejs.ShaderMaterial
import io.peekandpoke.klang.workshop.threejs.ShaderMaterialParameters
import io.peekandpoke.klang.workshop.threejs.Uniforms
import io.peekandpoke.klang.workshop.threejs.createShaderMaterial
import io.peekandpoke.klang.workshop.threejs.frustumCulled
import io.peekandpoke.klang.workshop.threejs.uniform
import io.peekandpoke.kraft.addons.threejs.js.MaterialSide
import io.peekandpoke.kraft.addons.threejs.js.Mesh
import io.peekandpoke.kraft.addons.threejs.js.PerspectiveCamera
import io.peekandpoke.kraft.addons.threejs.js.Scene
import io.peekandpoke.kraft.addons.threejs.js.WebGLRenderer
import io.peekandpoke.kraft.utils.jsObject

/**
 * The far land all round the theatre (KLANG-00509, round 1's pilot: the peaks): a ball round whoever looks, as the
 * sky is ([NightSky]), just inside it and drawn just after it, showing the land where the eye's ray meets it and the
 * sky through it everywhere else. The land is the one the wall behind the fence opens onto, read from the same
 * picture ([FarScene]: worked out once for the eye's ray through each pixel), so the two meet without a seam; the
 * wall's surface stays where it is, for the band's shadows. The sea, the peaks, the forest and space are drawn all
 * round so far ([VistaLook.ALL_ROUND]); for the abbey the band shows nothing.
 *
 * Its light is the land's on the wall: the same uniforms, handed in as [uniforms] (the sun, the mist, the land's level
 * and how far the fog before it hides it), and how far it shows ([show], 0 to 1).
 */
internal class PlaceBand(scene: Scene, uniforms: Uniforms) {

    /** How far the band shows, 0 (not at all) to 1. */
    private val shown = uniform(0.0)

    private val mesh: Mesh

    private val material: ShaderMaterial

    init {
        uniforms.asDynamic()["uBandShow"] = shown

        material = Three.addon.createShaderMaterial(jsObject<ShaderMaterialParameters> {
            this.uniforms = uniforms
            // (the land the program holds, [program]; the bindings name no defines)
            this.asDynamic()["defines"] = jsObject<dynamic> { this["VISTA"] = 0 }
            vertexShader = VERTEX
            fragmentShader = FRAGMENT
            transparent = true
            depthWrite = false
        })

        material.side = MaterialSide.BackSide
        mesh = Three.addon.createMesh(Three.addon.createSphereGeometry(radius = RADIUS, widthSegments = 48, heightSegments = 24), material)
        mesh.frustumCulled = false
        mesh.renderOrder = NightSky.ORDER + 1
        mesh.visible = false
        scene.add(mesh)
    }

    /** How far the band shows this frame, [show] from 0 (hidden) to 1; [drawn]: whether the land is drawn all round. */
    fun show(show: Double, drawn: Boolean) {
        val share = if (drawn) show.coerceIn(0.0, 1.0) else 0.0

        shown.value = share
        mesh.visible = share > 0.0
    }

    /** Takes the program of the land of kind [kind] ([VistaLook.kind]; 0: none): only that land's code in it. */
    fun program(kind: Int) {
        material.asDynamic().defines["VISTA"] = kind
        material.needsUpdate = true
    }

    /**
     * Compiles the band's program as it is now ahead ([Fence.warm]), in the [scene]'s lamps and fog, which three.js
     * keys its programs by (compiled alone, the band would get a program the show never draws with); gives the card's
     * promise of it.
     */
    fun compileAsync(renderer: WebGLRenderer, camera: PerspectiveCamera, scene: Scene): dynamic =
        renderer.asDynamic().compileAsync(mesh, camera, scene)

    /** Puts the band round [camera]: it goes with whoever looks, as the sky does. */
    fun follow(camera: PerspectiveCamera) {
        mesh.position.copy(camera.position)
    }

    private companion object {
        /** How far round the eye the band stands, in metres: just inside the sky (at 98). */
        const val RADIUS = 95.0

        val VERTEX = """
varying vec3 vWorld;
void main() {
  vec4 w = modelMatrix * vec4(position, 1.0);
  vWorld = w.xyz;
  gl_Position = projectionMatrix * viewMatrix * w;
  // on the far plane: behind everything else, however far the eye stands from the stage
  gl_Position.z = gl_Position.w * 0.99999;
}"""

        val FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
${FarScene.READ_GLSL}
uniform float uBandShow, uVistaLevel, uVeil;
varying vec3 vWorld;
void main() {
  vec3 dir = normalize(vWorld - cameraPosition);
  vec3 sun = vSun();
  float hidden = clamp(uVeil / ${SceneryManager.HIDDEN_FROM.toFixed(2)}, 0.0, 1.0);
  // the wood covers the whole sky: where the fog hides it whole, only its mist is left, and the land need not be
  // worked out at all (the dearest thing on the screen, KLANG-00515)
#if !defined(VISTA)
#define VISTA_WOOD 1
#elif VISTA == 3
#define VISTA_WOOD 1
#endif
#ifdef VISTA_WOOD
  if (uVeil >= ${SceneryManager.HIDDEN_FROM.toFixed(2)} && uVista > 2.5 && uVista < 3.5) {
    gl_FragColor = vec4(uVistaMist * 0.3 * uVistaLevel, uBandShow);
    if (uBandShow <= 0.002) {
      discard;
    }
    #include <tonemapping_fragment>
    #include <colorspace_fragment>
    return;
  }
#endif
  // the land as the far scene drew it at this pixel this frame ([FarScene])
  vec4 seen = farLand();
  float cover = seen.a;
  vec3 land = seen.rgb;
  // the wood's sky stands all round, over the night's: one sky for the land behind the fence and round the stadium,
  // so the fence's ends meet nothing (the maintainer, 2026-12-12: the two "should not meet")
#ifdef VISTA_WOOD
  if (uVista > 2.5 && uVista < 3.5) {
    // and the night's moon in it, where the night sky has it (NightSky's disc and halo), pale through the mist
    // (the maintainer, 2026-12-12: "Sadly the moon is gone")
    vec3 toMoon = normalize(vec3(${Sky.MOON.x.toFixed(4)}, ${Sky.MOON.y.toFixed(4)}, ${Sky.MOON.z.toFixed(4)}));
    float r = acos(clamp(dot(dir, toMoon), -1.0, 1.0)) / ${NightSky.PATCH.toFixed(3)};
    float disc = 1.0 - smoothstep(0.150, 0.165, r);
    float halo = 0.30 * exp(-r * 7.0) + 0.04 * exp(-r * 2.6);
    vec3 moon = vec3(0.92, 0.94, 1.0) * (disc * 0.4 + halo * 0.6);
    land += (vSky(dir, sun) + moon) * (1.0 - cover);
    cover = 1.0;
  }
#endif
  // as the fog behind the fence hides the land there, the land out here sinks into a dark mist (made see-through,
  // it let the night's dark show beside the fence)
  float a = cover * uBandShow;
  if (a <= 0.002) {
    discard;
  }
  vec3 c = mix(land / max(cover, 1e-4), uVistaMist * 0.3, hidden);
  gl_FragColor = vec4(c * uVistaLevel, a);
  #include <tonemapping_fragment>
  #include <colorspace_fragment>
}"""
    }
}
