# What makes scenery look spooky: research brief for a 3D-world agent

Research date: 10 Dec 2026. Companion to the brief on what makes landscapes beautiful. Purpose: give an agent building 3D worlds an evidence-based picture of what makes scenery feel eerie or spooky, and how to turn that into scene design. Claims marked *(synthesis)* are my own design inferences, not source findings. Evidence is mostly photo or simulation ratings with modest samples, so treat numbers and rankings as directional.

## 1. Bottom line

- Spookiness comes less from visible danger than from **uncertainty about danger**: limited sight lines, hiding places, no escape, and signs that something unseen could be present.
- A second, separate source is **deviation from the expected**: places that are almost normal but subtly wrong (empty, repetitive, mis-proportioned) feel uncanny.
- Darkness, cold desaturated colour, fog and sound (including very low frequencies) amplify both effects but are not the root cause.
- Spooky and beautiful are not opposites. *(synthesis)* The strongest horror scenes often keep a coherent, even attractive composition and then break one expectation, so the viewer feels the break.

## 2. What the research says

### 2.1 Prospect, refuge, concealment and entrapment

- Appleton's prospect-refuge theory says people feel safe where they can see (prospect) and hide (refuge). Popular commentary extends it: an exposed field gives prospect without refuge, and a dense forest or maze gives refuge without prospect. This extension is commentary, not a tested result.
- A study of 100 night-time street photos (31 raters) found prospect, concealment and entrapment together explained about 75% of the variance in perceived safety. More prospect meant more safety. Entrapment was the strongest negative predictor. Concealment correlated negatively but was not a significant predictor in the regression.
- In the same work, lighting explained about 20% of safety on its own, but its effect ran through prospect and entrapment, and added almost nothing once those were included. The design was correlational, so causation is not shown.
- A simulated-walk study found walks with higher visibility, fewer hiding places and more accessibility were seen as less dangerous and less fearful. Prospect-refuge changed perceived physical danger but not perceived social danger.
- A park study found vegetation that blocks views and offers concealment lowers perceived safety and lowers preference, with safety mediating the preference effect.
- A field-and-forest study found danger and fear ratings were strongly correlated. Visibility and ease of movement both lowered perceived danger. Feelings of entrapment appeared to mediate the link from concealment to danger.
- Takeaway: the key dials are **entrapment** (narrow, enclosed, hard to escape), **lost prospect** (short sight lines) and **concealment** (places for something to hide).

### 2.2 Mystery cuts both ways

- In urban alleys and field-forest paths, mystery predicted both higher perceived danger and higher preference, even though danger and preference were negatively related. Mystery rose with path curvature and fell with openness.
- A different forest study without paths found mystery negatively correlated with both preference and visual access, so results are mixed.
- Takeaway: curved paths and partial views create the pull of mystery and the tension of danger at once.

### 2.3 The uncanny valley of places

- A 2022 study (Diel and Lewis) rated 100 images (50 liminal-space photos, 25 artificial or architectural, 25 real photos). Uncanniness followed a cubic, N-shaped curve against realism, read by the authors as an uncanny valley for places. Abnormality, perceived threat, number of anomalies and lighting predicted uncanniness.
- People most often cited emptiness or lack of features, distorted sizes or proportions, displaced features and repetition. Hallway-type places rated more uncanny, though that was a post-hoc finding.
- In controlled virtual rooms, every distortion type raised uncanniness, and more anomalies raised it further. Empty spaces without people also raised it.
- Human presence did not simply calm things: it raised uncanniness in private rooms and lowered it only in distorted public rooms. The authors concluded the pattern mostly fits deviation from familiarity.
- Limits: modest samples (37 to 52 per experiment), self-report only, virtual renderings, and one type of human presence.
- A science-press explanation ties this to predictive processing: the brain constantly predicts what a space will be like, and when a space defies those expectations the sense of safety wavers.
- Fisher's weird and eerie (theory, not experiment): the weird is what does not belong where it is, and the eerie involves a failure of presence, such as something absent where something should be.

### 2.4 Darkness

- Ambient darkness is linked to fear for personal safety in the real world, and darkness is among the most often reported fear causes for game players. In a simulated suburb, the night version was rated more threatening and more arousing than the day version.
- Cinematographers describe fear of the dark as nearly universal and use directional light, silhouettes, underexposure and projected shadows. These are practitioner views, not experiments.
- Low-key lighting leaves parts of the image unreadable (a face, a hallway, a corner), and desaturated palettes are used to make worlds feel cold or sickly. One semiotic study of a single film described a desaturated palette of brown, grey-green and black plus chiaroscuro and backlighting. This is craft analysis, so weak evidence for general rules.

### 2.5 Dense vegetation, forests and social threat

- A UK study of about 800 people found a quarter felt vulnerable in forests, and many saw forests as dense, dark and dangerous. Folklore, fairy tales and horror films were suggested as influences. Managers responded by widening paths and clearing trees.
- A three-experiment study found women reported more fear and risk than men in woodlands, density effects were stronger for women, and social threats mattered more than animal threats.
- Takeaway: a watcher or intruder cue (a figure, a light, footprints) may carry more weight than a creature. Audience differences matter.

### 2.6 Sound, including infrasound

- A Canadian experiment with 36 students found that an inaudible 18 Hz tone raised cortisol and worsened mood. Another report described participants as more irritable and hearing music as sadder. Researchers themselves caution that this may only produce unexplained unease that people then attribute to a haunting.
- In a student study, participants exposed to infrasound spent less time exploring a frightening virtual environment. Sample details were not retrieved.
- Game designers stress leaving gaps so players fill them with their own fears, building the atmosphere slowly through sound, light and environment, and contrasting silence with sudden terror. These are practitioner accounts.
- Experimental work on sound and fear in horror games exists (physiological arousal, sound parameters), but I did not retrieve detailed findings; verify before relying on specific sound rules.

## 3. Implementation notes for a 3D-world agent

### 3.1 Spatial layout *(synthesis)*

- Shorten sight lines in the scare zone: dense trunks, ridges, curving paths and walls.
- Add entrapment: narrowing passages, cliffs or walls on both sides, one exit behind you.
- Provide concealment: dark gaps, behind-tree pockets, windows and doorways that hide interiors.
- Offer a distant glimpse of an open or lit area to raise tension without relief.

### 3.2 Making it feel wrong *(synthesis)*

- Use the four reported anomaly types: emptiness (strip features), repetition (identical trees, doors or lamps), displacement (an object out of place) and distorted proportions (too tall, too long, wrong scale).
- Increase the number of small anomalies gradually; the research found uncanniness rose with count.
- Remove life cues (no birds, insects or movement) where life should be, to create absence.

### 3.3 Light and colour *(synthesis)*

- Low-key lighting with pools of light and large unlit areas; partial silhouettes beat full darkness.
- Cool, desaturated palette with one tinted accent source; avoid uniform black so the player can still read shapes.
- Distance fog that hides depth and stacks layered shapes; keep a few ambiguous silhouettes in the haze.
- Use light to steer attention. Game designers have used lights such as headlights to pull players in a direction.

### 3.4 Sound *(synthesis)*

- Layer a quiet ambient bed with long silences, sparse unexplained sounds, and optional very low-frequency content. Treat infrasound as an unproven add-on and test comfort with players.

### 3.5 Pacing and fairness

- Build from safe to unsafe over time instead of everything at once.
- Avoid accidental frustration; fail states and poor navigation can destroy built-up atmosphere.
- Offer brightness settings so darkness stays playable.

### 3.6 Validation checklist *(synthesis)*

- Can the viewer see far enough to be curious but not far enough to feel safe?
- Is there at least one hiding place and one escape-limiting feature?
- Are there two or more small anomalies that break expectation?
- Is something expected missing (people, animals, sound)?
- Are shapes ambiguous rather than fully readable?
- Does the tension ramp up and release, rather than stay flat?

## 4. Confidence and gaps

- Reasonably consistent: entrapment, low prospect and concealment lower perceived safety; darkness raises threat ratings; deviations from the familiar raise uncanniness.
- Mixed: the role of mystery; the effect of human presence; infrasound (small sample, interpretation debated).
- Practitioner-based, not tested: colour palettes, film lighting rules, level-design and sound tips.
- Gaps: detailed tests of fog, colour temperature and specific horror-game environments; cultural differences in what feels spooky; individual fear sensitivity.
- Recommend player testing across a mix of audiences and measuring both fear and comfort.

## Sources

- Night-time street safety, prospect-refuge and lighting: https://pmc.ncbi.nlm.nih.gov/articles/PMC6130126
- Simulated walks, prospect-refuge and fear: https://openresearch.surrey.ac.uk/permalink/44SUR\_INST/15d8lgh/alma99515685902346
- Vegetation and perceived safety in city parks: https://res.mdpi.com/d\_attachment/sustainability/sustainability-11-06324/article\_deploy/sustainability-11-06324-v2.pdf
- Preference and perceived danger in field and forest settings: https://scholarworks.gvsu.edu/psy\_articles/22
- Mystery, danger and preference in alleys and forests: https://scholarworks.gvsu.edu/psy\_articles/7
- Legibility, mystery and visual access in forests: https://journals.sagepub.com/doi/10.1177/0013916504264138
- Uncanny valley of places (Diel and Lewis, 2022): https://orca.cardiff.ac.uk/151790/8/1-s2.0-S0272494422000895-main.pdf
- Eerie architecture and predictive processing (press): https://www.nationalgeographic.com/science/article/how-architecture-affects-fear-and-perception
- Fisher's weird and eerie: https://durham-repository.worktribe.com/OutputFile/1186735
- Darkness in virtual environments: https://peerj.com/articles/1743.pdf
- Lighting for terror (cinematographer view): https://theasc.com/articles/terror-through-lighting
- Horror colour and lighting semiotics: https://journal.uir.ac.id/index.php/j-lelc/article/download/27003/9400
- Horror aesthetics overview: https://fiveable.me/introduction-to-film-theory/key-terms/horror-aesthetics
- Fear of forests, University of St Andrews: https://news.st-andrews.ac.uk/?p=16160
- Gender, density and fear in woodlands: https://openresearch.surrey.ac.uk/esploro/outputs/journalArticle/Man-or-bear-How-gender-affects/991025266402346 and https://www.psypost.org/women-tend-to-feel-more-fearful-in-nature-especially-when-social-threats-are-present/
- Infrasound and unease: https://www.smithsonianmag.com/smart-news/worried-your-house-is-haunted-the-spooky-sensation-might-arise-from-a-surprisingly-simple-source-180988622/ , https://jpost.com/science/article-894693 and https://journals.macewan.ca/studentresearch/article/view/1398
- Horror game design accounts: https://www.cgmagonline.com/2017/07/01/creating-dread-design-decisions-behind-horror-games/ , https://store.epicgames.com/news/why-horror-games-are-so-scary , https://gamedeveloper.com/design/welcome-to-my-world-what-makes-for-great-horror-game-settings and https://bloody-disgusting.com/news/3227846/horror-declassified-a-look-at-lighting-in-horror-games/
- Horror game physiology and sound studies (not read in detail): https://archive-ouverte.unige.ch/unige:139638 and https://core.ac.uk/download/301020278.pdf
- Prospect-refuge commentary (hazard, exposed field, dense forest): https://lk.linkedin.com/in/mkamarakoon
