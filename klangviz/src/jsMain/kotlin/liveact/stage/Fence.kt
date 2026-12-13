/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.lights.Lamp
import io.peekandpoke.klang.viz.liveact.lights.SkyColors
import io.peekandpoke.klang.viz.liveact.lights.WorldLight
import io.peekandpoke.klang.viz.liveact.lights.WorldTime
import io.peekandpoke.klang.viz.liveact.mat4
import io.peekandpoke.klang.viz.liveact.quat
import io.peekandpoke.klang.viz.liveact.toFixed
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.workshop.threejs.CompiledShader
import io.peekandpoke.klang.workshop.threejs.RenderTargetOptions
import io.peekandpoke.klang.workshop.threejs.Uniform
import io.peekandpoke.klang.workshop.threejs.WebGLRenderTarget
import io.peekandpoke.klang.workshop.threejs.createColor
import io.peekandpoke.klang.workshop.threejs.createCylinderGeometry
import io.peekandpoke.klang.workshop.threejs.createInstancedMesh
import io.peekandpoke.klang.workshop.threejs.createWebGLRenderTarget
import io.peekandpoke.klang.workshop.threejs.depthWrite
import io.peekandpoke.klang.workshop.threejs.fog
import io.peekandpoke.klang.workshop.threejs.getRenderTarget
import io.peekandpoke.klang.workshop.threejs.onBeforeCompile
import io.peekandpoke.klang.workshop.threejs.scale
import io.peekandpoke.klang.workshop.threejs.set
import io.peekandpoke.klang.workshop.threejs.setRenderTarget
import io.peekandpoke.klang.workshop.threejs.uniform
import io.peekandpoke.klang.workshop.threejs.uniformsOf
import io.peekandpoke.kraft.addons.threejs.js.Color
import io.peekandpoke.kraft.addons.threejs.js.MaterialSide
import io.peekandpoke.kraft.addons.threejs.js.Mesh
import io.peekandpoke.kraft.addons.threejs.js.MeshStandardMaterial
import io.peekandpoke.kraft.addons.threejs.js.Object3D
import io.peekandpoke.kraft.addons.threejs.js.PerspectiveCamera
import io.peekandpoke.kraft.addons.threejs.js.Scene
import io.peekandpoke.kraft.addons.threejs.js.WebGLRenderer
import io.peekandpoke.kraft.utils.jsObject
import org.khronos.webgl.Float32Array
import org.khronos.webgl.set
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The back of the stage as a fence (`?stage=mesh`, [StageLook.Mesh]), built into [scene]: in place of the wall, a
 * chain-link wire mesh of dark bronze between dark steel posts, and some 2.5 m behind it a dark surface. Between the
 * two the haze stands ([FogBed.BehindMesh]), and on the surface, low behind the drummer, the sun glows (its colour
 * and brightness each frame: [light]).
 *
 * The front lamp lights both the wires and the surface behind, and the band's big shadows land on both: on the
 * surface, seen through the gaps, as a large dark shape (the alter egos), and on the wires in front of it, a little
 * smaller. The surface is black unless the front lamp is on, as the wall is.
 *
 * The two worlds (`?world=night`, [WorldLook]): the sun's size and height follow the time of day ([light]), and by
 * night and at ember the band's shadows on the surface behind become windows into a cold, moonlit world beyond it
 * ([beyond]): inside each shadow the surface shows a far land of hills under a night sky, seen with depth (it moves
 * against the surface as the camera moves); outside the shadows the surface stays as it is, and by night the lamps'
 * light on it, and half as much on the wires, leans cold and dims ([world], [WallLean]). In the ghosts the shadows are
 * pale figures in the ghosts' colour, there all the time, light standing in the haze with soft edges ([GHOST]), and
 * the surface around them glows in its deep ([world]).
 *
 * Hidden and shown again with [show] (the look turned over to the wall and back while the show plays: kept, so the
 * turn back costs no new materials). Everything it makes is in the scene and is freed with it. What the land behind
 * reads instead of working it out each frame comes from the stage's [toolbox], made before the show starts.
 */
class Fence internal constructor(scene: Scene, toolbox: Toolbox) {
    /** The wire mesh, the posts and the surface behind. */
    private val parts: List<Object3D>

    /**
     * The wire mesh and the posts, which fade where the scenery has no fence ([presence]), with their materials; the
     * surface behind stays (the land is drawn on it).
     */
    private val wires: List<Object3D>
    private val wireMaterials: List<MeshStandardMaterial>

    /** The posts: they cast the front lamp's shadows only while they stand more than half ([presence]). */
    private val postsMesh: Object3D

    /** How far the wire mesh and the posts stand ([presence]): 0 (gone) to 1. */
    private var standing = 1.0

    /** The land all round the theatre, where the land behind the fence is drawn all round ([PlaceBand]). */
    private val band: PlaceBand

    /** The land's near shapes, one at each end of the fence ([PlaceShapes]). */
    private val shapes: PlaceShapes

    /**
     * The colour of the land's own ground this frame, its rock in the mist ([vista]): what the plateau beyond the
     * scene's fog takes while the land is open, so the plateau and the land's rim are one stone (Stage).
     */
    val ground: Color = Three.addon.createColor(0)

    /** Whether the fence is shown ([show]): the land round it only with it. */
    private var shown = true

    /** The surface behind the mesh: black unless the front lamp is on. */
    private val backMaterial: MeshStandardMaterial

    /** The surface behind, drawn with [backMaterial]: the land through it is worked out in its shader. */
    private val back: Mesh

    /**
     * Which land the surface behind's program holds now ([VistaLook.kind]; 0: none, the wall closed): each land its own
     * program with only its code in it: a program with every land in it is the working reading of why Apple's cards ran
     * slowly even where the wall stood closed, until the Mac mini measures (KLANG-00515).
     */
    private var program = 0

    /** How many of the lands' programs are compiled ahead ([warm]). */
    private var warmed = 0

    /** The sun's glow as the surface and the wires take it: its colour times its brightness. */
    private val glow = vec()

    /** Where the sun's middle is on the surface behind (x, y), and how large its glow is against the size as made. */
    private val sunAt = Three.addon.createVector2(x = SUN_X, y = SUN_Y)
    private val sunSize = uniform(1.0)

    // The cold world through the band's shadows (see beyond): the front lamp's map of what it lights, where a place of
    // the world lands on it, where the lamp stands, and how much of the cold world shows (0: none, the surface as made)
    private val frontShadow: Uniform<dynamic> = uniform(null)
    private val frontShadowMatrix: Uniform<dynamic> = uniform(mat4())
    private val frontLamp = vec()
    private val beyondShare = uniform(0.0)

    // What lies behind where the wall opens ([vista]): which land, how far the wall is open, the time its water and
    // mist move by, the mist's colour, the sky's own colours low and high, and whether the front lamp's map is there
    // to read the band's shadows from
    private val vistaKind = uniform(0.0)
    private val vistaOpen = uniform(0.0)
    private val vistaTime = uniform(0.0)
    private val vistaMist = vec()
    private val skyLow = vec()
    private val skyHigh = vec()
    private val shadowReady = uniform(0.0)
    private val vistaShade = uniform(0.0)

    /**
     * How far the band's shadows may fall on the opened wall ([SceneryManager]'s screen, 0 to 1): the lamps' shadows
     * there go with it, as the windows and the ghosts do (on the closed wall they always fall).
     */
    private val screenShare = uniform(1.0)
    private val vistaVeil = uniform(0.0)

    // the eyes in the dead wood, four numbers a pair ([WoodEyes], the shader's uWoodEyes)
    private val woodEyes = Float32Array(4 * WoodEyes.PAIRS)
    private val woodEyesUniform = uniform(woodEyes)

    // how bright the land is: the stage's light coming up in a show that opens, as the sky and the surroundings do
    // (the maintainer, 2026-12-11: the land did not fade in with the rest, it was there from the first frame)
    private val vistaLevel = uniform(1.0)

    /**
     * The ghosts ([world], [WorldLight.ghostShare]): how far the band's shadows show the ghosts' pale light ([GHOST])
     * in place of the cold world's windows, that light, and the deep the surface behind sends of its own.
     */
    private val ghostShare = uniform(0.0)
    private val ghostPale = vec()
    private val ghostDepth = vec()

    /** The lamps' light on the surface behind and on the wires at the time of day ([world]). */
    private val backLean = WallLean()
    private val wireLean = WallLean()

    init {
        val glowUniform = uniform(glow)
        val sunAtUniform = uniform(sunAt)

        // the wire mesh: one plane, the wires worked out on it, the gaps between them see-through
        val meshMaterial = wireMaterial()

        meshMaterial.onBeforeCompile("fence-chain-link") { shader: CompiledShader ->
            shader.uniforms["uSunGlow"] = glowUniform
            shader.uniforms["uSunAt"] = sunAtUniform
            shader.uniforms["uSunSize"] = sunSize
            shader.vertexShader = shader.vertexShader.withWorld()
            wireLean.into(shader)
            shader.fragmentShader = shader.fragmentShader
                .replaceFirst("#include <common>", "#include <common>\nvarying vec3 vWorld;\nvarying vec2 vSurf;\n$SUN_GLOW\n$CHAIN_LINK")
                .replaceFirst(
                    "#include <color_fragment>",
                    "#include <color_fragment>\nfloat wCover, wRim, wShade; vec3 wNormal;\n" +
                        "chainLink(vSurf, wCover, wNormal, wRim, wShade);\n" +
                        // the wires' normal as the curve turns the mesh there
                        "float wTurn = -vSurf.x / ${CURVE.toFixed(1)};\n" +
                        "wNormal = vec3(wNormal.x * cos(wTurn) + wNormal.z * sin(wTurn), wNormal.y, " +
                        "-wNormal.x * sin(wTurn) + wNormal.z * cos(wTurn));\n" +
                        "diffuseColor.rgb *= wShade;\ndiffuseColor.a *= wCover;\nif (diffuseColor.a < 0.004) discard;",
                )
                .replaceFirst(
                    "#include <normal_fragment_maps>",
                    "#include <normal_fragment_maps>\nnormal = normalize((viewMatrix * vec4(wNormal, 0.0)).xyz);",
                )
                .replaceFirst(
                    "#include <emissivemap_fragment>",
                    // the glow behind catches the wires' edges, the more the nearer to the sun
                    "#include <emissivemap_fragment>\ntotalEmissiveRadiance += uSunGlow * sunGlow(vSurf) * 0.22 * wRim;",
                )
        }
        meshMaterial.side = MaterialSide.BackSide

        val mesh = Three.addon.createMesh(arc(radius = CURVE, high = HIGH), meshMaterial)
        mesh.position.set(0.0, HIGH / 2, CURVE_MIDDLE_Z)
        mesh.receiveShadow = true
        // after the haze behind it, before everything else see-through, which all stands in front of it
        mesh.renderOrder = ORDER
        scene.add(mesh)

        // the posts the mesh hangs on, a little in front of it; the front lamp throws their shadows onto the back
        val steel = postMaterial()
        // see-through as the mesh is, so the posts can fade with it (at 1 they draw as solid steel)
        steel.transparent = true
        val post = Three.addon.createCylinderGeometry(
            radiusTop = POST_RADIUS,
            radiusBottom = POST_RADIUS,
            height = HIGH,
            radialSegments = 12,
            heightSegments = 1,
            openEnded = true,
            thetaStart = 0.0,
            thetaLength = 2 * PI,
        )
        val posts = Three.addon.createInstancedMesh(geometry = post, material = steel, count = POSTS)
        val upright = quat()
        val asBuilt = vec(1.0, 1.0, 1.0)

        for (i in 0 until POSTS) {
            // none behind the band: they stand in pairs, the nearest well out to either side
            val out = POST_FIRST + (i / 2) * POST_EVERY
            val turn = (if (i % 2 == 0) -out else out) / CURVE
            val reach = CURVE - POST_RADIUS - 0.01

            posts.setMatrixAt(
                i,
                mat4().compose(
                    position = vec(reach * sin(turn), HIGH / 2, CURVE_MIDDLE_Z - reach * cos(turn)),
                    quaternion = upright,
                    scale = asBuilt,
                ),
            )
        }

        // in the mesh's place among what is see-through: the haze before and behind it falls before or after them by
        // its depth, as it does for the mesh (see-through themselves, at the default place they drew over the haze)
        posts.renderOrder = ORDER
        posts.castShadow = true
        posts.receiveShadow = true
        scene.add(posts)

        // the surface behind: dark, stained, the sun glowing on it low behind the drummer
        backMaterial = surfaceMaterial()
        backMaterial.asDynamic().defines["VISTA"] = program
        backMaterial.onBeforeCompile("fence-back-stains-sun-beyond") { shader: CompiledShader ->
            shader.uniforms["uSunGlow"] = glowUniform
            shader.uniforms["uSunAt"] = sunAtUniform
            shader.uniforms["uSunSize"] = sunSize
            shader.uniforms["uFrontShadow"] = frontShadow
            shader.uniforms["uFrontShadowMatrix"] = frontShadowMatrix
            shader.uniforms["uFrontLamp"] = uniform(frontLamp)
            shader.uniforms["uBeyond"] = beyondShare
            shader.uniforms["uGhost"] = ghostShare
            shader.uniforms["uGhostPale"] = uniform(ghostPale)
            shader.uniforms["uGhostDepth"] = uniform(ghostDepth)
            shader.uniforms["uVista"] = vistaKind
            shader.uniforms["uOpen"] = vistaOpen
            shader.uniforms["uVistaTime"] = vistaTime
            toolbox.uniforms().forEach { (name, value) -> shader.uniforms[name] = value }
            shader.uniforms["uWoodEyes"] = woodEyesUniform
            shader.uniforms["uVistaMist"] = uniform(vistaMist)
            shader.uniforms["uSkyLow"] = uniform(skyLow)
            shader.uniforms["uSkyHigh"] = uniform(skyHigh)
            shader.uniforms["uShadowReady"] = shadowReady
            shader.uniforms["uVistaShade"] = vistaShade
            shader.uniforms["uVeil"] = vistaVeil
            shader.uniforms["uVistaLevel"] = vistaLevel
            shader.uniforms["uScreen"] = screenShare
            shader.vertexShader = shader.vertexShader.withWorld()
            backLean.into(shader)
            shader.fragmentShader = shader.fragmentShader
                .replaceFirst("#include <common>", "#include <common>\nvarying vec3 vWorld;\nvarying vec2 vSurf;\n$SUN_GLOW\n$STAINS\n$BEYOND\n$GHOST\n$VISTA_GLSL\nuniform float uShadowReady, uVistaShade, uVeil, uVistaLevel, uScreen;")
                .replaceFirst(
                    "#include <color_fragment>",
                    // where the wall has opened only the mist is left of it, lying low: it takes the lamps' light
                    // faintly near the floor, hardly at all higher up; as the fog comes in ([VistaVeil]) it stands
                    // all the way up, pale and drifting, and takes the lamps' light as the wall did, the band's
                    // shadows falling on it
                    "#include <color_fragment>\nfloat stain = stains(vSurf);\nfloat opened = vistaOpen(vec3(vSurf, vWorld.z));\n" +
                        // how much of the lamps' shadows falls here: all on the wall, on the opened part only as far
                        // as the scenery lets the band's shadows show and the fog hides the land there (read in the
                        // lights, below)
                        "float shadowKeep = mix(1.0, uScreen * smoothstep(${SceneryManager.HIDDEN_FROM.toFixed(2)}, 1.0, uVeil), opened);\n" +
                        "float drift = 0.0;\n" +
                        "if (uVeil > 0.0) {\n" +
                        "  drift = vFbm(vSurf * vec2(0.16, 0.3) + vec2(uVistaTime * 0.05, uVistaTime * 0.012));\n" +
                        "}\n" +
                        "float fog = mix(mix(0.22, 0.0, smoothstep(2.0, 9.0, vWorld.y)), ${FOG_PALE.toFixed(2)} * (0.65 + 0.7 * drift), uVeil);\n" +
                        "diffuseColor.rgb *= mix(0.55 + 0.6 * stain, fog, opened);\n" +
                        // above where the surface stood before it rose for the land, it is there only where open
                        "if (vWorld.y > ${CLOSED_HIGH.toFixed(1)} && opened <= 0.0) discard;",
                )
                .replaceFirst(
                    "#include <lights_fragment_begin>",
                    // the lamps' shadows as far as they may fall here ([screenShare]): three.js's own lookup, wrapped
                    // for the lights only (a macro does not call itself, so the inner name is the function)
                    "#define getShadow(m, s, i, b, r, c) mix(1.0, getShadow(m, s, i, b, r, c), shadowKeep)\n" +
                        "#include <lights_fragment_begin>\n#undef getShadow",
                )
                .replaceFirst(
                    "#include <emissivemap_fragment>",
                    // the land through the opened wall, darker where the band's shadows fall into the mist, hidden
                    // as the fog comes in; the fog then holds what the wall held (the sun, the cold world through
                    // the shadows: `screen`); the sun of the land is the land's own
                    "#include <emissivemap_fragment>\n" +
                        "float screen = 1.0 - opened * (1.0 - uVeil);\n" +
                        "totalEmissiveRadiance += uSunGlow * sunGlow(vSurf) * (0.8 + 0.4 * stain) * screen;\n" +
                        // (branched on the uniforms, not on `opened`, which differs from pixel to pixel: the land's
                        // edges are worked out from how it changes between neighbouring pixels)
                        // (and not where the fog hides it whole: its share there is none, and working it out is the
                        // dearest thing on the screen, KLANG-00515)
                        "if (uOpen > 0.0 && uVista > 0.5 && uVeil < ${SceneryManager.HIDDEN_FROM.toFixed(2)}) {\n" +
                        "  float held = uShadowReady > 0.5 && uVistaShade > 0.0 ? windowAt(vWorld) * uVistaShade : 0.0;\n" +
                        "  totalEmissiveRadiance += uVistaLevel * opened * vista(vWorld) * (1.0 - 0.75 * held) * (1.0 - clamp(uVeil / ${SceneryManager.HIDDEN_FROM.toFixed(2)}, 0.0, 1.0));\n" +
                        "}\n" +
                        "totalEmissiveRadiance += uGhostDepth * (0.7 + 0.6 * stain);\n" +
                        "if (uBeyond > 0.0) {\n" +
                        "  if (uGhost < 1.0) {\n" +
                        "    totalEmissiveRadiance += uBeyond * windowAt(vWorld) * beyond(vWorld) * (1.0 - uGhost) * screen;\n" +
                        "  }\n" +
                        "  if (uGhost > 0.0) {\n" +
                        "    totalEmissiveRadiance += uBeyond * uGhost * ghostAt(vWorld, stain);\n" +
                        "  }\n" +
                        "}",
                )
        }
        backMaterial.side = MaterialSide.BackSide

        back = Three.addon.createMesh(arc(radius = CURVE + MESH_Z - BACK_Z, high = BACK_HIGH), backMaterial)
        back.position.set(0.0, BACK_HIGH / 2, CURVE_MIDDLE_Z)
        back.receiveShadow = true
        scene.add(back)

        parts = listOf(mesh, posts, back)
        wires = listOf(mesh, posts)
        postsMesh = posts
        wireMaterials = listOf(meshMaterial, steel)
        shapes = PlaceShapes(scene)
        band = PlaceBand(
            scene = scene,
            uniforms = uniformsOf(
                "uSunGlow" to glowUniform,
                "uSunAt" to sunAtUniform,
                "uSunSize" to sunSize,
                "uVista" to vistaKind,
                "uOpen" to vistaOpen,
                "uVistaTime" to vistaTime,
                "uWoodEyes" to woodEyesUniform,
                "uVistaMist" to uniform(vistaMist),
                "uSkyLow" to uniform(skyLow),
                "uSkyHigh" to uniform(skyHigh),
                "uVistaLevel" to vistaLevel,
                "uVeil" to vistaVeil,
                *toolbox.uniforms().toTypedArray(),
            ),
        )
    }

    /**
     * Compiles the next land's program ahead, the surface behind's and the band's round the eye ([PROGRAMS]), so no
     * frame of the show waits for one when its land comes: seen from [camera], in the lamps of the [scene] as they are
     * now, and where the floor is a mirror ([mirrored]) also as drawn into a picture (the mirror's: no tone mapping, so
     * another program); the lands' shapes with the first land. Call it once a frame before the show until it gives
     * true: every program begun, and every promise three.js gave for them kept (three.js watches the program it made
     * last for a material, so with a mirror the screen's program of the same frame is not watched itself; it went to
     * the card first). Lamps that cast otherwise when a land comes, or a fence or mirror first made later (a look
     * turned in the show), make three.js compile then. Works while its programs are keyed as three.js keys them when
     * it draws: a new three.js must check it again (the shadow map's type was one such key). Needs the renderer's
     * `compileAsync` (three.js r186 always has it).
     */
    fun warm(renderer: WebGLRenderer, camera: PerspectiveCamera, scene: Scene, mirrored: Boolean = false): Boolean {
        if (warmed >= PROGRAMS.size) {
            return pending == 0
        }

        val shown = program
        val seen = scene.visible
        val drawnTo = renderer.getRenderTarget()
        // a picture of a pixel to compile into as the mirror draws into its own, made and freed here
        val picture = if (mirrored) {
            val options = jsObject<RenderTargetOptions> { depthBuffer = false }

            Three.addon.createWebGLRenderTarget(width = 1, height = 1, options = options)
        } else {
            null
        }

        try {
            // the scene is hidden while the show gets ready (LiveAct): hidden, three.js gathers none of its lamps, and
            // a program made so is one for no lamps, never the one the show draws with
            scene.visible = true
            programFor(PROGRAMS[warmed])
            compileAhead(renderer = renderer, camera = camera, scene = scene, shapesToo = warmed == 0)

            if (picture != null) {
                renderer.setRenderTarget(picture)
                compileAhead(renderer = renderer, camera = camera, scene = scene, shapesToo = warmed == 0)
            }
        } finally {
            renderer.setRenderTarget(drawnTo)
            scene.visible = seen
            programFor(shown)
            picture?.dispose()
        }

        warmed++

        return false
    }

    /** How many of the programs [warm] began are not finished by the card yet. */
    private var pending = 0

    /**
     * The surface behind's and the band's programs as they are now (and the lands' shapes' where [shapesToo]),
     * compiled where the renderer draws to: made at
     * once, the waiting for them on the card's own time where it can (KHR_parallel_shader_compile), counted in
     * [pending] till then.
     */
    private fun compileAhead(renderer: WebGLRenderer, camera: PerspectiveCamera, scene: Scene, shapesToo: Boolean) {
        val shapesPromises = if (shapesToo) {
            shapes.compileAsync(renderer = renderer, camera = camera, scene = scene)
        } else {
            emptyList()
        }
        val promises = listOf(
            renderer.asDynamic().compileAsync(back, camera, scene),
            band.compileAsync(renderer = renderer, camera = camera, scene = scene),
        ) + shapesPromises
        val done = { _: dynamic -> pending-- }

        pending += promises.size
        promises.forEach { it.then(done, done) }
    }

    /** The surface behind and the band round the eye take the program of the land of kind [kind] (0: none). */
    private fun programFor(kind: Int) {
        if (kind == program) {
            return
        }

        program = kind
        backMaterial.asDynamic().defines["VISTA"] = kind
        backMaterial.needsUpdate = true
        band.program(kind)
    }

    /** Shows the fence ([visible]) or hides it, with all it holds kept: hidden, it is neither drawn nor casts. */
    fun show(visible: Boolean) {
        shown = visible

        for (part in parts) {
            part.visible = visible
        }

        presence(standing)
    }

    /**
     * How far the wire mesh and its posts stand this frame, [share] from 0 (gone: neither drawn nor casting) to 1 (as
     * made), where the scenery behind has no fence ([SceneryOffers.fence]: space, where its fine lit wires looked like
     * aliasing as the camera turned, the maintainer, 2026-12-13); the surface behind stays.
     */
    fun presence(share: Double) {
        // NaN-guard: a share of no number keeps the fence standing
        standing = if (share.isNaN()) 1.0 else share.coerceIn(0.0, 1.0)

        for (material in wireMaterials) {
            material.opacity = standing
            // fading, they no longer cut themselves into the haze drawn behind them after
            material.depthWrite = standing >= 1.0
        }

        // (three.js draws a shadow whole or not at all: the posts' shadows go in one step half way through the fade;
        // on the opened wall they have gone with the screen before, so the step shows on the part of the wall still
        // closed, as it opens or closes)
        postsMesh.castShadow = standing >= 0.5

        for (wire in wires) {
            wire.visible = shown && standing > 0.0
        }
    }

    /**
     * The lamps' light on the surface behind at the time of day [world] ([WallLean]): by night cold and dimmer; on
     * the wires half as much. In the ghosts ([WorldLight.ghostShare]) the windows show the ghosts' pale light in place
     * of the cold world, and the surface around them glows faintly in the colour's deep, at [level] (0 to 1: the
     * stage's light coming up in a show that opens, from pitch black; 1 otherwise; the windows take it with their share,
     * [beyond]), and as far as the scenery lets the ghosts show ([screen], [SceneryFrame.screen]).
     */
    fun world(world: WorldTime, level: Double = 1.0, screen: Double = 1.0) {
        // NaN-guard: a screen of no number lets nothing show
        screenShare.value = if (screen > 0.0) screen.coerceAtMost(1.0) else 0.0
        backLean.world(world)
        wireLean.world(world = world, share = WIRE_LEAN)
        ghostShare.value = WorldLight.ghostShare(world)

        val (pr, pg, pb) = WorldLight.ghostPale(world)
        val (dr, dg, db) = WorldLight.ghostDepth(world)
        // the deep glows only as far as the scenery lets the ghosts show (the windows go by [beyond]'s share)
        val deep = level * screen

        ghostPale.set(pr, pg, pb)
        ghostDepth.set(dr * deep, dg * deep, db * deep)
    }

    /**
     * Sets the fence for this frame: the front lamp at [front] (0 to 1) lights the surface behind, and the sun glows
     * in [sun] at [level] (from 0), [size] times as large as made, its middle [height] metres up the surface.
     */
    fun light(front: Double, sun: Color, level: Double, size: Double = 1.0, height: Double = SUN_Y) {
        backMaterial.color.setHex(LIT).scale(front)
        glow.set(sun.r, sun.g, sun.b).multiplyScalar(level * GLOW)
        sunSize.value = size
        sunAt.set(SUN_X, height)
    }

    /**
     * How much of the cold world shows through the band's shadows this frame: [share] from 0 (none, the surface as
     * made) to 1, where the front lamp [front] throws them, by its shadow map as the frame before drew it. None where
     * the lamp has no map yet (it is made at the first frame it casts).
     */
    fun beyond(front: Lamp, share: Double) {
        val shadow: dynamic = front.light.asDynamic().shadow
        val depth: dynamic = shadow?.map?.depthTexture

        if (depth == null) {
            // as the haze does (GroundFog.clearings): no freed map is kept, and the cold world waits for the new one
            frontShadow.value = null
            beyondShare.value = 0.0
            shadowReady.value = 0.0

            return
        }

        // the lamp's map is handed on whether the cold world shows or not: an empty shadow sampler disturbed the
        // lamp's own map in the haze (GroundFog.clearings), so it is empty for a frame at most here too
        frontShadow.value = depth
        shadowReady.value = 1.0
        frontShadowMatrix.value = shadow.matrix
        frontLamp.copy(front.light.position)
        beyondShare.value = if (share > 0.0) share else 0.0
    }

    /** Puts the land all round the theatre round [camera], where this frame is seen from ([PlaceBand.follow]). */
    fun follow(camera: PerspectiveCamera) {
        band.follow(camera)
    }

    /**
     * What lies behind where the wall opens this frame: the land [look] ([VistaLook]), the wall [open] that far (0
     * closed, the surface as made, to 1), the band's shadows darkening it as far as [shade] says (0 to 1: how far the
     * front lamp is on), at the time [t] (s; its water and mist move by it), in the light of the sky [sky] at this time
     * of day (none: the night sky as made, which has no light of its own), the fog before it [veil] thick (0: the land
     * shows, to 1: a screen the shadows fall on; [VistaVeil]), as bright as [level] says (0 to 1: the stage's light
     * coming up in a show that opens; 1 otherwise).
     */
    fun vista(look: VistaLook, open: Double, shade: Double, t: Double, sky: SkyColors?, veil: Double, level: Double = 1.0) {
        val made = sky ?: AS_MADE
        val (mr, mg, mb) = Vista.mist(made)

        vistaShade.value = shade
        vistaVeil.value = veil
        vistaLevel.value = level
        band.show(show = if (shown) open else 0.0, drawn = look in VistaLook.ALL_ROUND)
        shapes.show(look = if (shown && open > 0.5) look else VistaLook.Wall)
        vistaKind.value = look.kind.toDouble()
        programFor(look.kind.coerceAtLeast(0))
        vistaOpen.value = open
        vistaTime.value = t
        vistaMist.set(mr, mg, mb)
        skyLow.set(made.horizon.first, made.horizon.second, made.horizon.third)

        if (look == VistaLook.Forest) {
            // the wood has no edge: its floor goes into the sky's own colour at the horizon, as the wood does
            // (`vWoodFar`: the low sky and the mist)
            ground.asDynamic().setRGB(made.horizon.first + mr, made.horizon.second + mg, made.horizon.third + mb)
        } else if (look == VistaLook.Space) {
            // afloat in space: the plateau a dark deck, no mist's colour on it
            ground.asDynamic().setRGB(SPACE_DECK, SPACE_DECK, SPACE_DECK * 1.6)
        } else {
            ground.asDynamic().setRGB(mr * GROUND, mg * GROUND, mb * GROUND)
        }

        skyHigh.set(made.zenith.first, made.zenith.second, made.zenith.third)

        // the eyes in the dead wood, where each pair is now and how open
        for (pair in 0 until WoodEyes.PAIRS) {
            val glance = WoodEyes.at(pair = pair, t = t)

            woodEyes[4 * pair] = glance.round.toFloat()
            woodEyes[4 * pair + 1] = glance.high.toFloat()
            woodEyes[4 * pair + 2] = glance.far.toFloat()
            woodEyes[4 * pair + 3] = glance.open.toFloat()
        }
    }

    companion object {
        /** The lands' programs [warm] compiles ahead: none (the wall closed) and each land's kind ([VistaLook.kind]). */
        private val PROGRAMS = VistaLook.entries.map { it.kind }.filter { it >= 0 }.distinct().sorted()

        /** The night sky as made: no light of its own. */
        private val AS_MADE = SkyColors(horizon = Triple(0.0, 0.0, 0.0), zenith = Triple(0.0, 0.0, 0.0), stars = 1.0, toward = 0.0)

        /** Where the mesh hangs (the wall's place) and where the surface behind it stands, in metres along z. */
        const val MESH_Z = -8.0
        const val BACK_Z = -10.5

        /**
         * How the fence curves (the maintainer, 2026-12-12: "the fence should be curved ... like a giant monitor"): a
         * piece of a ring of this radius in metres, its middle where the flat fence stood ([MESH_Z], [BACK_Z]), its ends
         * bent some 8 m toward the audience; the curve's middle lies [CURVE_MIDDLE_Z] along z.
         */
        const val CURVE = 60.0

        const val CURVE_MIDDLE_Z = MESH_Z + CURVE

        /** How far before the mesh the haze behind it begins, in metres (GroundFog; what is drawn after it, ShadowEyes). */
        const val HAZE_BEFORE = 2.0

        /**
         * The land's ground against its mist's colour: the rock of its rim ([ground]); a mid tone, so the plateau
         * already begins the fade into the distance instead of cutting the total in two (KLANG-00509's boundaries).
         */
        private const val GROUND = 0.22

        /**
         * How high the surface behind stands, in metres: far over the fence, so the land opened in it ([VistaLook])
         * goes on up into its own sky and does not end at an edge in the picture (18 m, a little over the fence,
         * until 2026-12-11, when from the mixing desk the land stood as a lit rectangle in the night).
         */
        const val BACK_HIGH = 48.0

        /** How high the surface stands where no land is open in it, in metres: as it was made. */
        const val CLOSED_HIGH = 18.0

        /** The sun's middle on the surface behind: behind the drummer, low (his head is at some 1.9 m). */
        const val SUN_X = 0.0
        const val SUN_Y = 1.3

        /** The mesh's place among what is drawn see-through: after the haze, before all the rest. */
        const val ORDER = -50

        /** How much of the night's lean the wires take ([world]). */
        private const val WIRE_LEAN = 0.5

        /** How pale the fog is where it stands thick, as the wall's stone is at 1 (it takes the lamps' light). */
        private const val FOG_PALE = 0.75

        /** How bright the sun glows on the surface at its middle, at its full brightness. */
        private const val GLOW = 0.5

        /**
         * How far toward the front lamp a place of the surface behind is tested for the band's shadow, in metres: past
         * the fence's posts (some 2.5 m before the surface), short of the riser's back and the band (7 m and more).
         */
        private const val BAND_GAP = 4.0

        /** How far around that place the band's shadow is read as well, in metres: the window's soft edge. */
        private const val WINDOW_EDGE = 0.05

        /**
         * How many readings of the front lamp's map each ring of a ghost takes ([GHOST]): its body and its aura, each
         * this many.
         */
        private const val GHOST_TAPS = 16

        /**
         * How far around the place the ghost's body is read, in metres at the place the map is read ([BAND_GAP] toward
         * the lamp; on the surface some 1.3 times as far): its edge, soft over a few centimetres.
         */
        private const val GHOST_BODY = 0.035

        /**
         * How far around the place the ghost's aura is read, in metres as [GHOST_BODY]: how far inside a ghost is
         * brightest (its thick parts more than its thin arms) and how far its glow reaches out into the haze.
         */
        private const val GHOST_AURA = 0.32

        /** The mesh and the surface: as wide as the wall was, and as high. */
        private const val WIDE = 60.0
        private const val HIGH = 16.0

        /** The posts: how many, how far apart, how thick, and how far out to either side the nearest two stand. */
        // (6.4 m apart until 2026-12-11, the two nearest the middle at 3.2 m to either side, after Sirene's eyes in her
        // ghost stood right behind a post; the right one then cut through Rune's head in Der Schmetterling, and its
        // shadow through his shadow's hair. Between the players no place stays clear: the songs place them apart, and
        // the ghosts grow as the front lamp creeps. So none stands behind the band any more (the maintainer,
        // 2026-12-11: "move it even further... or no bars at all?"): the nearest two at 13 m to either side, out of
        // the total's picture, the chain link spanning the band unbroken)
        private const val POSTS = 4
        private const val POST_EVERY = 9.6
        private const val POST_FIRST = 13.0

        /** How much wider the front lamp's cone covers the surface behind when it has crept for the ghosts, in metres. */
        internal const val GHOST_WIDER = 3.2
        internal const val POST_RADIUS = 0.045

        /** The surface behind's colour where a lamp is on in full ([light]): the lamp's light makes it warm or cold. */
        internal const val LIT = 0x8a8f9c

        /**
         * The wires' material before the chain link goes into its shader ([CHAIN_LINK]): dark bronze, worn dull,
         * see-through where the wires leave gaps; no distance fog. Also the panels of "Meet the Band" (`HexFence`).
         * Dull rather than polished (roughness 0.34 and metalness 0.75 until 2026-12-11): polished, each lamp showed in
         * the wires as a scatter of bright dots (the maintainer: "dots from the lights on the fence that look like
         * artifacts rather than being lit").
         */
        internal fun wireMaterial(): MeshStandardMaterial {
            val material = Three.addon.createMeshStandardMaterial(jsObject {
                color = 0x5a4430
                roughness = 0.72
                metalness = 0.35
                transparent = true
            })

            material.fog = false

            return material
        }

        /** The posts' material: dark steel, no distance fog. */
        internal fun postMaterial(): MeshStandardMaterial {
            val material = Three.addon.createMeshStandardMaterial(jsObject {
                color = 0x2a2724
                roughness = 0.45
                metalness = 0.7
            })

            material.fog = false

            return material
        }

        /** The surface behind's material: black until a lamp's light is set on it ([LIT]), rough; no distance fog. */
        internal fun surfaceMaterial(): MeshStandardMaterial {
            val material = Three.addon.createMeshStandardMaterial(jsObject {
                color = 0x000000
                roughness = 0.9
            })

            material.fog = false

            return material
        }

        /**
         * A vertex shader that also hands on where each point is in the world (`vWorld`), and where it is on the
         * curved surface as if laid flat (`vSurf`: metres along the curve from its middle, and up).
         */
        private fun String.withWorld(): String = this
            .replaceFirst("#include <common>", "#include <common>\nvarying vec3 vWorld;\nvarying vec2 vSurf;")
            .replaceFirst(
                "#include <begin_vertex>",
                "#include <begin_vertex>\nvWorld = (modelMatrix * vec4(transformed, 1.0)).xyz;\n" +
                    "vSurf = vec2(${CURVE.toFixed(1)} * atan(vWorld.x, ${CURVE_MIDDLE_Z.toFixed(2)} - vWorld.z), vWorld.y);",
            )

        /**
         * A piece of an upright ring of [radius] round the curve's middle ([CURVE_MIDDLE_Z]), [high] metres high and
         * [WIDE] metres along the curve of [CURVE] (so the mesh and the surface behind it end together), its middle
         * straight ahead of the audience; its inside faces the stage.
         */
        private fun arc(radius: Double, high: Double) = Three.addon.createCylinderGeometry(
            radiusTop = radius,
            radiusBottom = radius,
            height = high,
            radialSegments = 96,
            heightSegments = 1,
            openEnded = true,
            thetaStart = PI - WIDE / 2 / CURVE,
            thetaLength = WIDE / CURVE,
        )

        /** Where the surface behind the fence stands along z, [x] metres out from the stage's middle. */
        fun backZ(x: Double): Double {
            val radius = CURVE + MESH_Z - BACK_Z

            return CURVE_MIDDLE_Z - sqrt(radius * radius - x * x)
        }

        /**
         * The sun on the surface at a place (x, y): a close glow, a wider one and a faint wide one, a little flatter
         * than round, its middle at about 1 at its brightest; its middle at `uSunAt`, `uSunSize` times as large as made.
         */
        internal val SUN_GLOW = """
uniform vec3 uSunGlow;
uniform vec2 uSunAt;
uniform float uSunSize;
float sunGlow(vec2 p) {
  vec2 d = (p - uSunAt) * vec2(1.0, 1.1) / uSunSize;
  float r2 = dot(d, d);
  return 0.75 * exp(-r2 / 1.0) + 0.22 * exp(-r2 / 5.0) + 0.04 * exp(-r2 / 30.0);
}"""

        /**
         * The chain link, at a place (x, y) on the mesh in metres: two families of round wires, diagonal, crossing in
         * diamonds 22 cm wide and 26 cm high, 1.5 cm thick. Gives how much of the pixel the wires cover (thin wires
         * spread over a pixel, and far off, where the diamonds come down to a few pixels, the mean of them, so they
         * do not shimmer), the wire's normal in the world (round across it; along it, each piece between two
         * crossings bows a little out and in, as the woven wire does), how near its edge the pixel is, and a dirt of
         * its own for each diamond.
         */
        internal val CHAIN_LINK = """
const vec2 CELL = vec2(0.22, 0.26);
const float WIRE = 0.0075;
void chainLink(vec2 p, out float cover, out vec3 n, out float rim, out float shade) {
  vec2 a = p / CELL;
  float u = a.x + a.y, v = a.x - a.y;
  // how far apart two wires of a family are, crosswise, is 1 / g metres
  float g = length(1.0 / CELL);
  float du = (u - floor(u + 0.5)) / g, dv = (v - floor(v + 0.5)) / g;
  float px = max(length(fwidth(p)), 1e-5);
  float w = 2.0 * WIRE, wide = max(w, px);
  float cu = clamp((0.5 * wide - abs(du)) / px + 0.5, 0.0, 1.0) * (w / wide);
  float cv = clamp((0.5 * wide - abs(dv)) / px + 0.5, 0.0, 1.0) * (w / wide);
  float near = 1.0 - (1.0 - cu) * (1.0 - cv);
  float mean = 1.0 - (1.0 - w * g) * (1.0 - w * g);
  cover = mix(near, mean, smoothstep(0.12, 0.35, px * g));
  // the nearer wire: across it and along it, in the world
  bool first = abs(du) < abs(dv);
  float s = clamp((first ? du : dv) / WIRE, -1.0, 1.0);
  vec3 across = normalize(vec3(1.0 / CELL.x, first ? 1.0 / CELL.y : -1.0 / CELL.y, 0.0));
  vec3 along = vec3(-across.y, across.x, 0.0);
  float runs = first ? v : u;
  float side = mod(floor(runs) + floor((first ? u : v) + 0.5), 2.0) * 2.0 - 1.0;
  float bow = 0.9 * (fract(runs) - 0.5) * side;
  n = normalize(vec3(0.0, 0.0, 1.0) * sqrt(1.0 - s * s) + across * s + along * bow);
  rim = s * s;
  // each diamond a little dirtier or cleaner than the next
  shade = 0.7 + 0.6 * fract(sin(dot(floor(vec2(u, v)), vec2(12.9898, 78.233))) * 43758.5453);
}"""

        /**
         * The cold world beyond the surface, for a place of it (in the world): `windowAt` is how much the place lies in
         * the band's shadow from the front lamp, 0 to 1, read from the lamp's map [BAND_GAP] m toward the lamp (so the
         * fence's posts open no window) and [WINDOW_EDGE] m around (a soft edge of a few millimetres on the surface);
         * six readings of the map, only where the cold world shows at all (the ghosts read it their own way, [GHOST]).
         * `beyond` is what the window shows, the light it sends: a night sky, silver blue at the horizon and deep blue higher up, with the glow of a moon high
         * to the left; far hills, 60 m behind the surface, dark blue, their ridges caught by the moon, mist lying in
         * the valley before them; nearer hills with a few bare trees, 18 m behind, nearly black. Where the ray from the camera through the place
         * meets each layer gives the depth: the land moves against the surface as the camera moves.
         */
        private val BEYOND = """
uniform highp sampler2DShadow uFrontShadow;
uniform mat4 uFrontShadowMatrix;
uniform vec3 uFrontLamp;
uniform float uBeyond;
uniform float uGhost;
uniform vec3 uGhostPale;
uniform vec3 uGhostDepth;

float lampHeldBack(vec3 at) {
  vec4 c = uFrontShadowMatrix * vec4(at, 1.0);
  if (c.w <= 0.0) return 0.0;
  c.xyz /= c.w;
  if (c.x < 0.0 || c.x > 1.0 || c.y < 0.0 || c.y > 1.0 || c.z > 1.0) return 0.0;
  return 1.0 - texture(uFrontShadow, c.xyz);
}

float windowAt(vec3 world) {
  vec3 toLamp = normalize(uFrontLamp - world);
  vec3 near = world + toLamp * ${BAND_GAP.toFixed(3)};
  vec3 across = normalize(cross(toLamp, vec3(0.0, 1.0, 0.0))) * ${WINDOW_EDGE.toFixed(3)};
  vec3 up = normalize(cross(across, toLamp)) * ${WINDOW_EDGE.toFixed(3)};
  float held = 2.0 * lampHeldBack(near) + lampHeldBack(near + across) + lampHeldBack(near - across) +
    lampHeldBack(near + up) + lampHeldBack(near - up);
  return smoothstep(0.15, 0.85, held / 6.0);
}

// a ridge of hills along x: its height at x, in metres
float ridgeAt(float x, float seed) {
  return 1.8 * sin(x * 0.09 + seed) + 1.0 * sin(x * 0.27 + 2.0 * seed) + 0.35 * sin(x * 0.83 + 3.0 * seed);
}

// how much of a layer of land, [dist] metres behind the surface, covers the ray, with how far above its ridge the ray is
float landAt(vec3 world, vec3 dir, float dist, float base, float seed, float trees, out float above) {
  vec2 at = world.xy + dir.xy * (dist / -dir.z);
  float ridge = base + ridgeAt(at.x, seed);
  // a few bare trees on the ridge: thin spikes
  ridge += trees * pow(max(0.0, sin(at.x * 5.3 + seed) * sin(at.x * 1.7 + 4.0 * seed)), 14.0);
  above = at.y - ridge;
  float edge = fwidth(above) + 1e-4;
  return clamp(0.5 - above / edge, 0.0, 1.0);
}

vec3 beyond(vec3 world) {
  vec3 dir = normalize(world - cameraPosition);
  dir.z = min(dir.z, -0.05);
  // the sky: silver blue at the horizon, where the moonlit mist lies, deep blue higher up
  float rise = dir.y / -dir.z;
  vec3 light = mix(vec3(0.13, 0.16, 0.22), vec3(0.005, 0.009, 0.026), smoothstep(-0.02, 0.16, rise));
  // the moon's glow, high to the left
  float m = max(dot(normalize(dir), normalize(vec3(-0.5, 0.3, -1.0))), 0.0);
  light += vec3(0.55, 0.62, 0.8) * (0.3 * pow(m, 300.0) + 0.06 * pow(m, 24.0));
  float above;
  // the far hills, dark blue in the mist, their ridges caught by the moon
  float far = landAt(world, dir, 60.0, 4.2, 1.3, 0.0, above);
  light = mix(light, vec3(0.01, 0.015, 0.03) + vec3(0.08, 0.09, 0.11) * exp(min(above, 0.0) * 6.0), far);
  // mist lying in the valley before them
  light += vec3(0.04, 0.05, 0.07) * exp(-abs(above + 1.6) * 1.2) * far;
  // the near hills, nearly black, with trees, their ridges caught faintly
  float near = landAt(world, dir, 18.0, 1.3, 4.1, 1.4, above);
  light = mix(light, vec3(0.002, 0.003, 0.007) + vec3(0.04, 0.05, 0.07) * exp(min(above, 0.0) * 10.0), near);
  return 1.3 * light;
}"""

        /**
         * The ghosts ([WorldLight.ghostShare]), for a place of the surface behind and its stain: `ghostAt` is the light
         * the band's shadow sends there, as a figure of pale light standing in the haze. It reads the front lamp's map
         * as [BEYOND] does ([BAND_GAP] m toward the lamp), but in two discs of [GHOST_TAPS] readings each, spread evenly
         * (each turned on from the one before by the golden angle) and turned as a whole by a turn of its own for each
         * pixel: the body, [GHOST_BODY] m around, gives the figure and its soft edge; the aura, [GHOST_AURA] m around,
         * makes the thick parts brighter than the thin ones and glows out a little beyond the edge. Lower down the
         * figure dims into the haze on the floor, and the surface's stains show through it.
         *
         * Why so many readings (the maintainer, 2026-11-21, "heavy aliasing around the bodies"): the windows' five
         * readings in a cross, made wider for the ghosts, laid five copies of each figure over one another, a short
         * way apart; each copy's edge was the map's own, hard at its points, and the light rose in steps of a sixth
         * from one copy to the next. Sixteen readings over a disc rise in sixteenths, and the turn for each pixel breaks
         * what is left of the copies into a fine grain.
         */
        private val GHOST = """
vec3 ghostAt(vec3 world, float stain) {
  vec3 toLamp = normalize(uFrontLamp - world);
  vec3 near = world + toLamp * ${BAND_GAP.toFixed(3)};
  vec3 across = normalize(cross(toLamp, vec3(0.0, 1.0, 0.0)));
  vec3 up = normalize(cross(across, toLamp));
  // the turn for this pixel (interleaved gradient noise), and the golden angle the readings turn on by
  float turn = 6.2831853 * fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
  vec2 dir = vec2(cos(turn), sin(turn));
  mat2 golden = mat2(-0.7373688, 0.6754903, -0.6754903, -0.7373688);
  float body = 0.0;
  float aura = 0.0;
  for (int i = 0; i < $GHOST_TAPS; i++) {
    float r = sqrt((float(i) + 0.5) / ${GHOST_TAPS}.0);
    body += lampHeldBack(near + (across * dir.x + up * dir.y) * (r * ${GHOST_BODY.toFixed(3)}));
    aura += lampHeldBack(near + (across * dir.y - up * dir.x) * (r * ${GHOST_AURA.toFixed(3)}));
    dir = golden * dir;
  }
  body /= ${GHOST_TAPS}.0;
  aura /= ${GHOST_TAPS}.0;
  float shape = smoothstep(0.1, 0.9, body);
  float inside = smoothstep(0.2, 0.9, aura);
  float rise = 0.5 + 0.5 * smoothstep(0.2, 3.0, world.y);
  float light = shape * (0.45 + 0.55 * inside) * rise * (0.6 + 0.6 * stain) + 0.3 * aura * aura;
  return uGhostPale * light;
}"""

        /**
         * The surface's stains, at a place (x, y) in metres: large soft patches and runs down it, about 0 to 1, 0.5 on
         * the mean.
         */
        internal val STAINS = """
float stains(vec2 p) {
  float patches = sin(p.x * 1.3 + 2.0 * sin(p.y * 0.7)) * sin(p.y * 1.1 + p.x * 0.4);
  float finer = sin(p.x * 3.7 - p.y * 2.9) * sin(p.y * 4.3 + p.x * 0.8);
  float runs = sin(p.x * 23.0 + 4.0 * sin(p.x * 3.1)) * (0.5 + 0.5 * sin(p.y * 0.9 + p.x * 5.0));
  return clamp(0.5 + 0.25 * patches + 0.15 * finer + 0.08 * runs, 0.0, 1.0);
}"""
    }
}
