/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.peekandpoke.klang.viz.liveact.band.dress.ClothPattern
import io.peekandpoke.klang.viz.liveact.band.dress.DressedBody
import io.peekandpoke.klang.viz.liveact.band.dress.HairPart
import io.peekandpoke.klang.viz.liveact.band.dress.INLAY_GLSL
import io.peekandpoke.klang.viz.liveact.band.dress.Lacquer
import io.peekandpoke.klang.viz.liveact.band.dress.Muscles
import io.peekandpoke.klang.viz.liveact.band.dress.pattern
import io.peekandpoke.klang.workshop.threejs.SkinnedMesh
import io.peekandpoke.klang.workshop.threejs.createBufferGeometry
import io.peekandpoke.klang.workshop.threejs.createFloat32Attribute
import io.peekandpoke.kraft.addons.threejs.ThreeJsAddon
import io.peekandpoke.kraft.addons.threejs.js.Material
import io.peekandpoke.kraft.addons.threejs.js.MaterialParameters
import io.peekandpoke.kraft.addons.threejs.js.MeshStandardMaterial
import io.peekandpoke.kraft.utils.jsObject
import kotlin.math.abs

/** The shader sources [material]'s change makes of three.js's own physical shader: (vertex, fragment). */
private fun compiled(three: ThreeJsAddon, material: Material): Pair<String, String> {
    val lib: dynamic = three.raw.ShaderLib.physical
    val shader: dynamic = js("({})")

    shader.vertexShader = lib.vertexShader
    shader.fragmentShader = lib.fragmentShader
    shader.uniforms = js("({})")
    material.asDynamic().onBeforeCompile(shader)

    return shader.vertexShader.unsafeCast<String>() to shader.fragmentShader.unsafeCast<String>()
}

/**
 * The lacquer's material (`?skin=lacquer`), on real three.js: what it splices into three.js's physical shader. Not
 * how it looks: the test browser has no graphics card, the stills judge that.
 */
class LacquerSpec : StringSpec({

    "every pattern's gold lines go into a physical material with a clear coat, as metal in the pattern's lines" {
        withThree { three ->
            Three.addon = three

            // the lines' cover is the mean over the pixel's width, the smaller of the two angles' widths
            ClothPattern.Pinstripe.inlay shouldBe "klStripes(atan(p.z, p.x) * 4.14, (atan(-p.z, -p.x) + PI) * 4.14, 0.03)"
            INLAY_GLSL shouldContain "float klStripes(float x, float x2, float w) { float fw = max(min(fwidth(x), fwidth(x2)), 1e-4); " +
                "return (klPulse(x + 0.5 * fw, w) - klPulse(x - 0.5 * fw, w)) / fw; }"

            for (cloth in ClothPattern.entries) {
                val material = Lacquer.lacquerFor(name = "sirene_dark", cloth = cloth, hair = null, room = null)
                val (vertex, fragment) = compiled(three, material)

                material.asDynamic().isMeshPhysicalMaterial.unsafeCast<Boolean>() shouldBe true
                material.asDynamic().clearcoat.unsafeCast<Double>() shouldBe 1.0
                material.asDynamic().name.unsafeCast<String>() shouldBe "sirene_dark_lacquer"
                vertex shouldContain "vRest = position;"
                fragment shouldContain INLAY_GLSL
                // a pattern that goes round the body hands its lines the angle both ways, each starting on its own side
                if (cloth.inlay.contains("klStripes(") && cloth.inlay.contains("atan(p.z, p.x)")) {
                    Regex("atan\\(-p\\.z, -p\\.x\\) \\+ PI").findAll(cloth.inlay).count() shouldBe
                        Regex("atan\\(p\\.z, p\\.x\\)").findAll(cloth.inlay).count()
                }
                // the gold at one place, and the pixel's as the mean of four places in it
                fragment shouldContain "float klInlayAt(vec3 p) { ${cloth.before} return clamp(${cloth.inlay}, 0.0, 1.0); }"
                fragment shouldContain "float klGold = klInlay();"
                Regex("klInlayAt\\(vRest").findAll(fragment).count() shouldBe 4
                fragment shouldContain "uniform vec3 uKlGold;"
                fragment shouldContain "diffuseColor.rgb = mix(diffuseColor.rgb, uKlGold, klGold);"
                fragment shouldContain "uniform vec3 uKlGlow;"
                fragment shouldContain "totalEmissiveRadiance += uKlGlow * klGold;"
                // as polished as made, duller where its lines are fine on the screen
                fragment shouldContain "float klFine = smoothstep(0.00100, 0.00400, length(fwidth(vRest)));"
                fragment shouldContain "float klRough = mix(0.180, 0.340, klFine);"
                fragment shouldContain "roughnessFactor = mix(roughnessFactor, klRough, klGold);"
                fragment shouldContain "metalnessFactor = mix(metalnessFactor, 1.0, klGold);"
                fragment shouldContain "material.clearcoat *= mix(1.0, 0.250, klGold);"
                // the feet as dark shoes: the colour and the coat, the lines on them too
                fragment shouldContain "klGold);\nfloat klShoe = mix(0.25, 1.0, smoothstep(0.08, 0.13, vRest.y));\n" +
                    "diffuseColor.rgb *= klShoe;"
                fragment shouldContain "material.clearcoat *= klShoe;"
                // no glitter in the lacquer
                fragment shouldNotContain "spangle"
            }
        }
    }

    "the lacquer's own emission is black, and its one emission line is the gold's glow" {
        // (the glow is zero but where the stage has gone dark for it, WorldLight.glowShare; since 2026-11-29)
        withThree { three ->
            Three.addon = three

            val material = Lacquer.lacquerFor(name = "rune_dark", cloth = ClothPattern.Diamonds, hair = null, room = null)
            val emissive: dynamic = material.asDynamic().emissive
            val original = three.raw.ShaderLib.physical.fragmentShader.unsafeCast<String>().lines().toSet()
            val added = compiled(three, material).second.lines().filter { it !in original }

            listOf(emissive.r, emissive.g, emissive.b).map { it.unsafeCast<Double>() } shouldBe listOf(0.0, 0.0, 0.0)
            // (the colour, the roughness, the metalness, the coat and, since 2026-11-29, the glow)
            added.filter { it.contains("klGold") }.size shouldBe 6
            added.filter { it.contains("missive", ignoreCase = true) } shouldBe listOf("totalEmissiveRadiance += uKlGlow * klGold;")
        }
    }

    "the muscles' fibres go into the shader where a body has them, and nothing of them where it has not" {
        withThree { three ->
            Three.addon = three

            val muscles = Muscles(
                from = Array(4 * Muscles.COUNT) { 0.1 },
                to = Array(4 * Muscles.COUNT) { 0.2 },
                ends = Muscles.Ends(neck = 1.4, wrist = 0.9, ankle = 0.1, wristOut = 0.25),
                hair = -1 to -1,
            )

            fun lacquer(under: Muscles?) =
                Lacquer.lacquerFor(name = "a_dark", cloth = ClothPattern.Spiral, hair = null, room = null, muscles = under, fibres = 1.0)

            val plain = compiled(three, lacquer(under = null))
            val (vertex, fragment) = compiled(three, lacquer(under = muscles))

            // (else three.js would hand the one the other's program)
            lacquer(under = null).asDynamic().customProgramCacheKey().unsafeCast<String>() shouldNotBe
                lacquer(under = muscles).asDynamic().customProgramCacheKey().unsafeCast<String>()

            plain.first shouldNotContain "vRestN"
            plain.second shouldNotContain "klFibre"

            // every place it is spliced in at, each by one line of its own: three.js may rename any of them
            vertex shouldContain "varying vec3 vRestN;"
            vertex shouldContain "vRestN = normal;"
            vertex shouldContain "vKlSkin = 1.0;"
            fragment shouldContain "vec4 klFibre(vec3 p, vec3 n, float px) {"
            fragment shouldContain "normal = klBend(normal, "
            fragment shouldContain "clearcoatNormal = klBend(clearcoatNormal, "
            fragment shouldContain "material.clearcoatRoughness + klDull"
        }
    }

    "the muscles are put by the body's joints and size, their ends on its skin; none at strength 0 and in the hair" {
        withThree { three ->
            Three.addon = three

            // a body twice the stock one's size (the trunk 1.056 m from the hip to the neck), its skin a few points
            val joints = listOf(
                "kneeL" to Triple(0.2, 2.0, 0.0), "neck" to Triple(0.0, 3.056, 0.0), "elbowL" to Triple(0.4, 3.0, 0.0),
                "wristL" to Triple(0.5, 2.4, 0.0), "handL" to Triple(0.6, 1.9, 0.0), "ankleL" to Triple(0.2, 1.1, 0.0),
                "toeL" to Triple(0.2, 0.2, 0.0), "hair2" to Triple(0.0, 3.2, 0.0), "hair3" to Triple(0.0, 3.0, 0.0),
            )
            // (the last point is the hair's, just where the chest's first muscle begins: no skin)
            val skin = arrayOf(0.02, 2.9, 0.3, -0.02, 2.9, 0.3, 0.4, 2.9, 0.1, 0.2, 0.3, 0.1, 0.024, 2.97, 0.26)
            val bones = Array(4 * 5) { i -> if (i == 16) 7.0 else 0.0 }
            val weights = Array(4 * 5) { i -> if (i % 4 == 0) 1.0 else 0.0 }
            val geometry: dynamic = three.createBufferGeometry()
            val mesh: dynamic = js("({ skeleton: {} })")

            geometry.setAttribute("position", three.createFloat32Attribute(skin, 3))
            geometry.setAttribute("skinIndex", three.createFloat32Attribute(bones, 4))
            geometry.setAttribute("skinWeight", three.createFloat32Attribute(weights, 4))
            mesh.geometry = geometry
            mesh.skeleton.bones = joints.map { (name, _) -> jsObject<dynamic> { this.name = name } }.toTypedArray()
            mesh.skeleton.boneInverses = joints.map { (_, at) ->
                val matrix: dynamic = three.create<Any>("Matrix4")

                matrix.makeTranslation(-at.first, -at.second, -at.third)
            }.toTypedArray()

            fun body(cloth: ClothPattern) =
                DressedBody(
                    mesh = mesh.unsafeCast<SkinnedMesh>(),
                    material = js("({})").unsafeCast<MeshStandardMaterial>(),
                    cloth = cloth,
                    hair = null,
                )

            val muscles = Muscles.under(body = body(ClothPattern.Spiral), fibres = 0.5)!!

            Muscles.under(body = body(ClothPattern.Spiral), fibres = 0.0) shouldBe null
            Muscles.under(body = body(ClothPattern.Strands), fibres = 0.5) shouldBe null
            muscles.from.size shouldBe 4 * Muscles.COUNT
            muscles.to.size shouldBe 4 * Muscles.COUNT

            // the chest's first: from the breastbone to the upper arm, on the left, its belly's half width 4 cm on the stock body
            fun near(a: Double, b: Double) = (abs(a - b) < 1e-5) shouldBe true

            listOf(0.02, 2.9, 0.3, 0.08).forEachIndexed { i, v -> near(muscles.from[i], v) }
            listOf(0.4, 2.9, 0.1).forEachIndexed { i, v -> near(muscles.to[i], v) }
            near(muscles.ends.neck, 3.056)
            near(muscles.ends.wrist, 1.9)
            near(muscles.ends.wristOut, 0.6)
            near(muscles.ends.ankle, 0.2)
            muscles.hair shouldBe (7 to 8)
        }
    }

    "the gold's colour is the shader's uniform: as made (0.9, 0.64, 0.26), or the one handed in, shared" {
        withThree { three ->
            Three.addon = three

            val made = Lacquer.lacquerFor(name = "sirene_dark", cloth = ClothPattern.Spiral, hair = null, room = null)
            val shared = Lacquer.goldUniform()
            val first = Lacquer.lacquerFor(name = "rune_dark", cloth = ClothPattern.Diamonds, hair = null, room = null, gold = shared)
            val second = Lacquer.lacquerFor(name = "beben_dark", cloth = ClothPattern.Spiral, hair = null, room = null, gold = shared)

            fun goldOf(material: Material): dynamic {
                val shader: dynamic = js("({})")

                shader.vertexShader = three.raw.ShaderLib.physical.vertexShader
                shader.fragmentShader = three.raw.ShaderLib.physical.fragmentShader
                shader.uniforms = js("({})")
                material.asDynamic().onBeforeCompile(shader)

                return shader.uniforms.uKlGold
            }

            val gold = goldOf(made).value

            listOf(gold.x, gold.y, gold.z).map { it.unsafeCast<Double>() } shouldBe listOf(0.9, 0.64, 0.26)
            (goldOf(first) === shared) shouldBe true
            (goldOf(second) === shared) shouldBe true
        }
    }

    "a head with combed-back hair gets lacquered strands, and its own program" {
        withThree { three ->
            Three.addon = three

            val hair = HairPart(centre = vec(0.0, 1.6, 0.0), radius = 0.1)
            val combed = Lacquer.lacquerFor(name = "skalpell_dark", cloth = ClothPattern.Spiral, hair = hair, room = null)
            val plain = Lacquer.lacquerFor(name = "beben_dark", cloth = ClothPattern.Spiral, hair = null, room = null)

            compiled(three, combed).second shouldContain "mix(0.30, 0.06, shine)"
            compiled(three, plain).second shouldNotContain "in_hair"
            combed.asDynamic().customProgramCacheKey().unsafeCast<String>() shouldNotBe
                plain.asDynamic().customProgramCacheKey().unsafeCast<String>()
        }
    }

    "the suit's combed-back hair is the same as before the lacquer shared it" {
        withThree { three ->
            Three.addon = three

            val material = three.createMeshStandardMaterial(js("({})").unsafeCast<MaterialParameters>())

            pattern(material = material, kind = ClothPattern.Spiral, hair = HairPart(centre = vec(0.0, 1.6, 0.0), radius = 0.1))

            val fragment = compiled(three, material).second

            fragment shouldContain "roughnessFactor = mix(roughnessFactor, mix(0.62, 0.07, shine), in_hair); }"
            fragment shouldContain "vec3(0.0000, 1.6000, 0.0000)) / 0.1000;"
        }
    }
})
