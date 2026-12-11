# What makes landscapes beautiful: research brief for a 3D-world agent

Research date: 10 Dec 2026. Purpose: give an agent building 3D worlds an evidence-based picture of what makes a landscape read as beautiful to people, what makes it read as unappealing, and how to turn that into scene design. Evidence strength is flagged throughout. Claims marked *(synthesis)* are my own design inferences, not findings from a source.

## 1. Bottom line

- Beauty in landscapes is best explained by a mix of **innate tendencies** (depth, water, healthy vegetation, safe-but-open space), **perceptual fluency** (natural fractal-like structure, clear depth cues) and **learned or cultural taste** (childhood landscapes, familiarity, social meaning of objects).
- No single theory is fully confirmed. Prospect-refuge, the savanna hypothesis and the Kaplan preference matrix all have mixed or inconsistent evidence. Treat them as useful design heuristics, not laws.
- The most robust, design-usable findings: natural content beats built content on average, water and healthy vegetation raise preference, depth and legibility matter, mid-range natural complexity is favoured, and unity of colour (one dominant hue plus accents) tends to score well.
- For a **3D world**, the scene is also something a player moves through, so composition, wayfinding and lighting matter as much as static beauty.

## 2. What the research says

### 2.1 Prospect and refuge (Appleton, 1975)

- Idea: people like places that give a wide view (prospect) together with a sense of safety (refuge). Appleton later added hazard as the tension that gives both meaning.
- Evidence: a 2016 meta-analysis found support for both prospect and refuge in natural environments, but also evidence against and neutral findings, and concluded the quantitative evidence is inconsistent. Urban and interior studies supported prospect more than refuge. Design fields often cite the theory with only qualitative backing.
- Takeaway: use as a layout heuristic (open view plus a sheltered edge), not as a guarantee.

### 2.2 Savanna hypothesis (Orians, Heerwagen, Balling and Falk)

- Idea: an evolved liking for open, tree-dotted land with water. Children in some studies favoured savanna scenes more strongly than adults, with preferences shifting toward the familiar with age and experience.
- Counter-evidence: a 2018 three-context study did not find a universal savanna preference; rainforest imagery was the most preferred across all three contexts. A 2022 paper argues the preference may be broader, park-like landscapes rather than savanna strictly.
- Cross-cultural work with five indigenous, mostly rural populations found consensus within some landscape categories but not universal agreement, and warns of Western sampling bias.
- Takeaway: park-like, semi-open scenes are a safe default for Western audiences, but do not assume universality.

### 2.3 Kaplan preference matrix: coherence, complexity, legibility, mystery

- Coherence (the scene hangs together) and complexity (enough variety) are judged from the picture plane. Legibility (you could find your way) and mystery (more to discover if you go further) are inferred from implied depth.
- Evidence: one reviewer concluded the matrix has not produced reproducible results, and a meta-analysis found mystery results mostly neutral or contrary. A separate study found mystery is positively related to preference when it is properly defined and when the viewer feels safe, with visual access moderating the effect.
- Takeaway: aim for order plus richness, with partial concealment (a path bending out of sight, a ridge hiding the next valley) rather than total concealment.

### 2.4 Natural fractal structure

- Natural forms repeat structure across scales. Studies report that mid-range fractal dimensions have wide appeal, and that fractal dimension of landscape silhouettes relates to preference. A 2019 study found fractal dimension of extracted edges correlated best with desire to explore a scene.
- Caveats: a follow-up study found individual differences, so the universal claim is fragile. Popular claims of large stress-reduction percentages come from press coverage, not verified here; do not rely on them.
- Reference points found: a cloud-like image around 1.3 and a briar patch around 1.8 on the 1 to 2 scale for 2D images. Plain fBm terrain patches are noted around 2.1 (a surface, so a different scale).
- Unverified from my background knowledge, not from this research: preference peaks are often described around roughly 1.3 to 1.5 for 2D images. Check before using as a hard target.

### 2.5 Nature, water and vegetation

- Natural landscapes score higher than built ones on average. Water tends to raise preference in landscape studies, but effect size depends on type: mountain water was preferred over swampy or contaminated water, and in one review green vegetation mattered more than water.
- Vegetation and water together explained the aesthetic quality in a riparian restoration study (vegetation around 53 percent). Better quality followed greater plant abundance, more vegetation patches and patch types, clearer water and larger water surface.
- One mountain-stream study found respondents preferred roughly 30 percent water and 40 percent green vegetation in the frame. This is a single, context-specific study of stream structures; use it as a starting point only.

### 2.6 Human-made elements

- Not uniformly negative. A large UK crowd-rated dataset found that some built structures (churches, towers, cottages) could raise scenic ratings, while large uniform expanses of green such as sports fields did not score highly.
- An eye-tracking study found temples raised valuation of a mountain scene while modern hotels lowered it. Another study found judgements of wind turbines were shaped by moral associations, not only looks.
- Takeaway: well-integrated, culturally resonant structures can help; intrusive, modern or uniform ones tend to hurt. *(synthesis)* Style and context matter more than the mere presence of buildings.

### 2.7 Depth cues and atmospheric (aerial) perspective

- Distant objects look paler, lower in contrast, less saturated and cooler or bluer. Aerial perspective lowers contrast at all spatial frequencies, so it is not the same as blur. Experimental work identified colour contrast and blur as the main monocular cues involved.
- Takeaway: layered ridgelines fading into haze give strong depth and mood.

### 2.8 Colour, season and light

- A scene with one dominant hue plus a few accent colours tended to score higher in park-colour studies. One wetland study reported about 70 to 75 percent dominant hue, about 20 percent evergreen and 5 to 7 colour types as the high-scoring configuration. It is a single regional study, so treat it as a hint.
- Seasonal findings conflict. An urban green-space study found autumn most preferred and winter least, with an inverted-U relation between seasonal diversity and quality. A wetland-park study scored orange-yellow winter scenes highest. Treat season as a variable to test, not a fixed ranking.
- Sky and time of day: physically based sky models use Rayleigh and Mie scattering so colour shifts with sun altitude. Real-time rendering experts also note lighting does not have to be physically correct; artists adjust it for look.

### 2.9 Restoration (Ulrich, Kaplans)

- Stress Recovery Theory and Attention Restoration Theory explain why natural views feel good: fast recovery from arousal, and effortless fascination that rests directed attention. The two accounts have been debated.
- Virtual nature can produce restorative effects similar to photographs or video of nature. One VR study found only perceived restorativeness differed significantly between low- and high-realism forests, though trends favoured high realism. Another found real outdoor nature improved mood where VR did not.

### 2.10 Individual and cultural differences

- People tend to favour landscapes like those of their childhood, and feel more at home in them, though they attach more easily to qualities with suggested innate significance.
- Education and age affected preference in some studies. Judgement of landscapes is also shaped by cultural history such as the picturesque and sublime traditions.

## 3. What makes landscapes look unappealing (as supported above)

- Low coherence plus high clutter (random noise with no organising structure).
- Monotony or uniform expanses with no layering or focal interest.
- Intrusive modern or industrial elements that break the natural pattern.
- Flat, low-contrast scenes with no depth cues.
- Signs of degradation: contaminated or swampy water, unhealthy vegetation.
- Over-dense vegetation: one study suggested keeping greenery near 40 percent of the frame.
- Hazy, grey or winter-bare conditions rated lower in seasonal studies.

## 4. Implementation notes for a 3D-world agent

### 4.1 Terrain

- Plain Perlin noise looks soft and rolling, unlike real terrain. Plain fBm is statistically uniform, whereas nature is not.
- Add thermal and hydraulic erosion, plus varied roughness by region, to get ridges, ravines and believable drainage. Erosion can also be layered in real time on a low-resolution base.
- *(synthesis)* Keep a mix of smooth and rugged zones, and make rivers follow plausible drainage so water reads as natural.

### 4.2 Vegetation and ecosystems

- Place plants by terrain properties (height, slope, moisture) rather than uniform scatter. Research systems model competition and age; production games use ecotopes that jointly drive asset types, density, colour, weather, effects, sound and wildlife.
- *(synthesis)* Cluster plants in patches with varied age and species, mix understorey layers, and keep one dominant hue per biome with a few accents.

### 4.3 Composition and wayfinding

- Level designers use views and vistas, landmarks, leading lines, framing, pinching and contrast to steer attention. Eyes go to contrast in colour, shape, light and movement.
- *(synthesis)* Build each vista with foreground, midground and background layers, an anchor landmark, and a partly hidden route to create legible mystery.

### 4.4 Atmosphere and light

- Use a physically based sky and aerial perspective (Rayleigh and Mie scattering) so distance fades toward blue-grey with reduced contrast and saturation.
- *(synthesis)* Favour low sun angles for hero views, with warm key light against cool shadows, and drive fog density by distance to preserve layered ridgelines.

### 4.5 Palette and variety

- *(synthesis)* One dominant hue (about 70 percent) plus a few accents, with seasonal variants. Autumn palettes scored best in studies.

### 4.6 Quick validation checklist *(synthesis)*

- Three or more depth layers visible from key viewpoints?
- One clear focal point or landmark per vista?
- Water or healthy vegetation in or near key views?
- Any intrusive or uniform built elements?
- Fractal-like detail at several scales, not one repeating scale?
- Distance fade lowers contrast and saturation and shifts cooler?
- Is there a sheltered edge near an open view, and a path that hints at more?

## 5. Confidence and gaps

- Strong consensus: nature over built, depth cues, water and vegetation raise preference, and restorative effects of nature views.
- Mixed or contested: prospect-refuge, universal savanna preference, mystery, universal fractal preference.
- Single-study numbers (30 percent water, 40 percent green, 70 to 75 percent dominant hue): use as starting values and tune by testing.
- Not covered: motion, sound and interaction effects on beauty in games, and player-testing data. Recommend playtests or preference surveys with the target audience.

## Sources

- Dosen and Ostwald, prospect-refuge meta-analysis: https://link.springer.com/article/10.1186/s40410-016-0033-1
- Jay Appleton overview: https://en.wikipedia.org/wiki/Jay\_Appleton
- Kaplan, Perception and landscape (USFS): https://research.fs.usda.gov/treesearch/27585
- Van der Jagt et al., validity of the preference matrix: https://eprints.whiterose.ac.uk/99427/3/Van%20der%20Jagt\_2014%29LUP%20Manuscript\_final%20draft%20before%20publication.pdf
- Mystery and visual access study: https://core.ac.uk/download/18311741.pdf
- Street et al., fractal preference: https://pmc.ncbi.nlm.nih.gov/articles/PMC4877522
- Patuano, fractal dimension and landscape preference: https://www.research.ed.ac.uk/en/publications/investigating-landscape-preference-using-fractal-geometry/
- Hagerhall et al., silhouette fractal dimension: https://research.slu.se/en/publications/fractal-dimension-of-landscape-silhouette-outlines-as-a-predictor/
- Savanna hypothesis, 2018 test: https://www.frontiersin.org/articles/10.3389/fpsyg.2018.02485/full
- Pleistocene hypothesis, 2022: https://www.ncbi.nlm.nih.gov/pmc/articles/PMC9191227/
- Cross-cultural reappraisal, Hagerhall et al.: https://www.frontiersin.org/journals/psychology/articles/10.3389/fpsyg.2018.00822/full
- Adevi and Grahn, childhood landscapes: https://ideas.repec.org/a/taf/clarxx/v37y2012i1p27-49.html
- Vegetation and water aesthetic quality: https://www.frontiersin.org/articles/10.3389/fevo.2021.735905/full
- Preference for water, literature review: https://stud.epsilon.slu.se/9749/1/andersson\_h\_%20160912.pdf
- Mountain stream water and green proportions: https://mdpi.com/2073-4441/12/11/3116
- Scenic-or-Not and built structures: https://www.scientificamerican.com/podcast/episode/teaching-computers-to-enjoy-the-view/
- Human structures and eye tracking: https://www.mdpi.com/2073-445X/10/10/1102
- Wind turbine judgements: https://mediatum.ub.tum.de/doc/1767564/1767564.pdf
- Aerial perspective: https://eclecticlight.co/2015/04/23/making-space-4-aerial-perspective/ and https://web.mit.edu/9.35/www/archives/2020/vision/gallery/aerialperspective/index.html
- Wetland plant colour and seasons: https://www.mdpi.com/2071-1050/18/1/386 and https://wenyan-xu.github.io/files/9Effects.pdf
- Stress recovery and attention restoration: https://psych.utah.edu/\_resources/documents/psych4130/Ulrich%20et%20al\_1991.pdf and https://www.apa.org/monitor/apr01/greengood.html
- Virtual nature restoration: https://pubmed.ncbi.nlm.nih.gov/20950174/ , https://pmc.ncbi.nlm.nih.gov/articles/PMC7889877 and https://mountainscholar.org/bitstreams/a3115b9c-620c-496d-a34d-44017a0a6142/download
- Procedural terrain: https://klasses.cs.uchicago.edu/archive/2015/fall/23700-1/final-project/MusgraveTerrain00.pdf , https://www.cs.purdue.edu/homes/bbenes/papers/Galin19CGF.pdf and https://gamedeveloper.com/programming/procedural-terrain
- Vegetation and ecotopes: https://fr2.slideshare.net/guerrillagames/gpubased-procedural-placement-in-horizon-zero-dawn and https://people.cs.uct.ac.za/\~Jgain/wp-content/papercite-data/pdf/gain2017.pdf
- Level design composition: https://code.tutsplus.com/level-design-views-and-vistas--cms-25036a , https://unity.com/blog/level-design-basics and https://gamedeveloper.com/design/composition-in-level-design
- Sky and atmosphere rendering: https://dev.epicgames.com/documentation/unreal-engine/sky-atmosphere-component-in-unreal-engine and https://diglib7.eg.org/bitstream/handle/10.1111/cgf14050/v39i4pp013-022.pdf
- Real-time lighting need not be physically correct (Ghost of Tsushima): https://www.advances.realtimerendering.com/s2021/jpatry\_advances2021/index.html
