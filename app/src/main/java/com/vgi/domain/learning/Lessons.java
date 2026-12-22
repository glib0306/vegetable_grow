package com.vgi.domain.learning;

import com.vgi.domain.learning.Lesson.Exercise;
import com.vgi.domain.learning.Lesson.Question;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * FR-030 the built-in lessons. General guidance written for home and small-farm growers; local
 * conditions, extension-service advice and product labels take precedence.
 */
public final class Lessons {

    /** Correct answers needed to pass a quiz, as a share of its questions. */
    public static final double PASS = 0.75;

    private Lessons() { }

    private static Question q(String text, int answer, String why, String... options) {
        return new Question(text, options, answer, why);
    }

    private static String[] s(String heading, String body) {
        return new String[]{heading, body};
    }

    public static final List<Lesson> ALL = Collections.unmodifiableList(Arrays.asList(

        new Lesson("CULTIVATION", "From seed to harvest", "Cultivation tutorial", 6, new String[][]{
            s("Choosing what to grow", "Match the crop to the season and the space. Warm-season crops such as tomato, "
                    + "pepper, cucumber and bean are damaged by frost and grow best when days are above about 20 °C. "
                    + "Cool-season crops such as lettuce, spinach, cabbage, broccoli and peas tolerate light frost and "
                    + "tend to bolt or turn bitter in heat. Tools → Crop Suitability compares a crop with a location."),
            s("Sowing", "Seeds need moisture, air and the right temperature to germinate. A common rule is to sow at a "
                    + "depth of about two to three times the seed's width; very fine seed such as lettuce is pressed "
                    + "onto the surface. Keep the medium moist but not waterlogged: seeds without oxygen rot."),
            s("Transplanting and spacing", "Transplant when seedlings have one or two true leaves and roots hold the "
                    + "plug together. Harden them off over about a week by putting them outside for longer each day. "
                    + "Spacing decides how much light, water and nutrients each plant gets: plants set too close compete "
                    + "and stay damp, which invites disease."),
            s("Care through the season", "Water deeply and less often rather than a little every day, so roots grow "
                    + "down. Mulch keeps soil moist and cool and holds back weeds. Look at your plants at least once a "
                    + "week: a problem found early is cheaper to fix."),
            s("Harvest", "Pick at the right stage, not the largest size: beans and cucumbers become tough and seedy, and "
                    + "regular picking keeps many crops producing. Harvest in the cool of the morning and cool the "
                    + "produce quickly."),
        }, new Question[]{
            q("Which of these is a cool-season crop?", 0,
                    "Lettuce tolerates cool weather and light frost; tomato, cucumber and pepper are warm-season crops.",
                    "Lettuce", "Tomato", "Cucumber", "Pepper"),
            q("What is a common rule for sowing depth?", 1,
                    "About two to three times the seed's width; very fine seed is only pressed onto the surface.",
                    "On the surface for every seed", "About 2–3 times the seed's width", "Always 5 cm", "As deep as possible, to keep it moist"),
            q("What is hardening off?", 2,
                    "Seedlings raised indoors are put outside for longer each day, so the move does not shock them.",
                    "Letting the soil dry out before sowing", "Pinching off the first flowers", "Gradually getting indoor seedlings used to outdoor conditions", "Adding fertilizer before transplanting"),
            q("Why pick beans and cucumbers young and often?", 3,
                    "Old fruit turns tough and seedy, and a plant carrying ripe fruit slows down producing new ones.",
                    "They are lighter to carry", "It prevents frost damage", "It makes the plant taller", "Older fruit is tough and seedy, and the plant slows down"),
        }, Exercise.PLANT_BATCH, "Plant a batch at one of your locations: Farm → tap a location → Plant a batch."),

        new Lesson("BIOLOGY", "How plants grow", "Plant biology", 6, new String[][]{
            s("Photosynthesis", "Leaves use the energy of light to turn carbon dioxide from the air and water from the "
                    + "roots into sugars, and release oxygen. The sugars fuel growth and are stored in roots, fruits and "
                    + "seeds. More light, up to a point, means more sugar, which is why fruiting crops need full sun."),
            s("Respiration", "Every living cell, roots included, burns sugar with oxygen to get energy, day and night. "
                    + "Roots in waterlogged soil cannot get oxygen and die back, which is why too much water can make a "
                    + "plant wilt just like too little."),
            s("Transpiration", "Water evaporates from leaves through small pores called stomata. This pulls water and "
                    + "dissolved nutrients up from the roots and cools the leaf. When the roots cannot keep up, the "
                    + "stomata close, the plant wilts and growth stops."),
            s("Growth stages", "Plants move through germination, seedling, vegetative growth (leaves, stems and roots), "
                    + "flowering, fruiting or bulking, and maturity. Temperature mostly sets the pace: within a crop's "
                    + "range, warmer means faster. Day length starts the next stage in some crops; onions, for example, "
                    + "form bulbs once days are long enough. VGI's growth simulation counts growing-degree days (heat "
                    + "above a base temperature) for this reason."),
            s("Roots", "Most of the fine roots that take up water and nutrients are in the top 30 cm or so of soil. "
                    + "They need air as well as water, so loose, well-drained soil grows bigger root systems."),
        }, new Question[]{
            q("Photosynthesis makes sugar from…", 1,
                    "Carbon dioxide and water, using the energy of light; oxygen is released.",
                    "Oxygen and nitrogen", "Carbon dioxide and water, using light", "Soil minerals only", "Water and oxygen at night"),
            q("Why can too much water make a plant wilt?", 2,
                    "Roots need oxygen; in waterlogged soil they suffocate, die back and can no longer take up water.",
                    "Water washes the color out", "The leaves absorb too much water", "Roots in waterlogged soil lack oxygen and die back", "It cools the soil too much"),
            q("What does transpiration do?", 3,
                    "Evaporation from the leaves pulls water and nutrients up from the roots and cools the leaves.",
                    "Makes seeds", "Takes nitrogen from the air", "Turns sugar into starch in the roots", "Moves water and nutrients up and cools the leaves"),
            q("What mainly sets the pace from one growth stage to the next?", 0,
                    "Within a crop's range, warmer temperatures speed development; that is what degree days measure.",
                    "Temperature", "Moonlight", "The color of the pot", "The planned harvest date"),
        }, Exercise.OBSERVATION, "Record a growth observation: open a batch → Add Observation."),

        new Lesson("SOIL", "Soil and growing media", "Soil science", 6, new String[][]{
            s("Texture", "Soil is made of sand (coarse, drains fast, holds few nutrients), silt, and clay (very fine, "
                    + "holds water and nutrients but drains slowly and compacts). Loam, a balanced mix, suits most "
                    + "vegetables. You can judge texture by feel: sand is gritty, silt smooth like flour, and moist clay "
                    + "is sticky and forms a ribbon when squeezed between finger and thumb."),
            s("Structure and organic matter", "Good soil forms crumbs with pores between them for air and water. "
                    + "Organic matter such as compost, manure and crop residues builds those crumbs, holds water and "
                    + "feeds soil life. Adding compost every season is the most reliable improvement for both sandy and "
                    + "clay soils. Do not dig or walk on wet soil: it destroys the structure."),
            s("pH", "pH measures acidity on a scale from 0 to 14, where 7 is neutral. Most vegetables grow best between "
                    + "about 6.0 and 7.0, where most nutrients are easiest to take up. Lime raises pH; elemental sulfur "
                    + "lowers it, slowly. Change pH gradually and test again rather than guessing."),
            s("Containers and soilless media", "Garden soil packs down in pots. Use a potting mix based on peat or "
                    + "coco coir with perlite for air. Coco and rockwool hold almost no nutrients of their own, so "
                    + "plants in them depend on what you feed."),
            s("Testing", "A laboratory or kit test of pH and the main nutrients every one to three years tells you what "
                    + "to add, and what not to. Record tests in Soil & Fertilizer so the trend is visible."),
        }, new Question[]{
            q("Which particle holds the most water and nutrients?", 2,
                    "Clay particles are tiny and have a huge surface that holds water and nutrients.",
                    "Sand", "Silt", "Clay", "Gravel"),
            q("In which pH range do most vegetables grow best?", 3,
                    "About 6.0 to 7.0, where most nutrients are available to roots.",
                    "4.0–5.0", "8.0–9.0", "Exactly 7.5", "6.0–7.0"),
            q("What raises soil pH?", 0,
                    "Lime. Elemental sulfur, peat and ammonium fertilizers lower pH.",
                    "Lime", "Elemental sulfur", "Peat", "Ammonium fertilizer"),
            q("What reliably improves both sandy and clay soils?", 1,
                    "Organic matter: in sand it holds water and nutrients, in clay it opens the structure.",
                    "Adding sand", "Adding organic matter such as compost", "Digging it when wet", "Leaving it bare"),
        }, Exercise.SOIL_TEST, "Record a soil test for one of your locations: Soil & Fertilizer → Add Soil Test."),

        new Lesson("FERTILIZER", "Feeding plants", "Fertilizer education", 7, new String[][]{
            s("The nutrients", "Plants need nitrogen (N) for leaves and growth, phosphorus (P) for roots, flowers and "
                    + "energy transfer, and potassium (K) for water control, fruit quality and disease resistance. They "
                    + "also need calcium, magnesium and sulfur, and small amounts of micronutrients such as iron, "
                    + "manganese, zinc, boron, copper and molybdenum."),
            s("Reading a label", "The three numbers on a bag are its grade: the percentage by weight of nitrogen (N), "
                    + "phosphate (P₂O₅) and potash (K₂O). A 10 kg bag of 10-10-10 holds 1 kg of nitrogen. P₂O₅ is about "
                    + "44 % phosphorus and K₂O about 83 % potassium, which is why VGI shows both forms."),
            s("Organic and mineral", "Mineral fertilizers dissolve quickly and give exact doses. Organic materials "
                    + "(compost, manure, blood meal, bone meal) release nutrients slowly as soil life breaks them down "
                    + "and also improve the soil, but their content varies. Many growers use both."),
            s("How much and when", "Base the dose on a soil test and the crop's needs. Split nitrogen into several "
                    + "smaller doses during growth instead of one large one: less is washed out, and the crop gets it "
                    + "when it needs it. Too much nitrogen gives lush leaves, few fruits and soft growth that pests "
                    + "like; too much fertilizer at once can burn roots with salt."),
            s("Safety", "Store fertilizers dry and out of children's reach, follow the rate on the label, and keep "
                    + "manure-based products off leafy crops close to harvest."),
        }, new Question[]{
            q("In a 15-15-15 fertilizer, the first number is…", 3,
                    "The grade is always N, then P₂O₅, then K₂O.",
                    "Potassium", "Phosphate", "Calcium", "Nitrogen"),
            q("How much nitrogen is in 20 kg of 10-5-5?", 0,
                    "10 % of 20 kg is 2 kg of nitrogen.",
                    "2 kg", "0.5 kg", "1 kg", "10 kg"),
            q("A crop with huge leaves and few fruits most likely got too much…", 1,
                    "Excess nitrogen pushes leaf growth at the expense of flowers and fruit.",
                    "Potassium", "Nitrogen", "Calcium", "Boron"),
            q("Why split nitrogen into several doses?", 2,
                    "Smaller doses are less likely to be washed below the roots and match what the crop uses.",
                    "It looks tidier", "It raises soil pH", "Less is washed out and the crop gets it when needed", "Labels require it"),
        }, Exercise.FERTILIZER_APPLIED, "Record a fertilizer application you made: Soil & Fertilizer → Record Fertilizer."),

        new Lesson("IRRIGATION", "Watering well", "Irrigation education", 6, new String[][]{
            s("How much water a crop uses", "Water use follows the weather. Reference evapotranspiration (ET₀) is "
                    + "what a short, well-watered grass would use in a day: roughly 1–3 mm in cool, cloudy weather and "
                    + "5–8 mm in hot, sunny, windy weather. A crop uses ET₀ × its crop coefficient (Kc), which is low "
                    + "for seedlings and highest at full canopy and flowering. 1 mm over 1 m² is 1 litre. This is the "
                    + "FAO-56 method used by VGI's irrigation calculator."),
            s("When to water", "Check the soil, not the calendar: water when the top few centimetres are dry but the "
                    + "root zone is still slightly moist. Wilting at midday that recovers by evening is heat stress; "
                    + "wilting early in the morning means the plant needs water, or its roots are damaged."),
            s("How to water", "Water deeply so the whole root zone is wetted, then let the surface dry. Water the soil, "
                    + "not the leaves: wet leaves spread many diseases. Watering in the morning loses less to "
                    + "evaporation than at midday and lets leaves dry before night."),
            s("Methods", "Drip irrigation delivers about 90 % of the water to the roots; sprinklers lose much more to "
                    + "wind and evaporation; a hose or can is fine for small areas if the water goes on slowly. Mulch "
                    + "cuts evaporation from the soil surface."),
            s("Containers", "Pots dry out much faster than beds, may need water every day in summer, and must drain "
                    + "freely. Water until a little runs out of the bottom."),
        }, new Question[]{
            q("A crop's water use is estimated as…", 0,
                    "Reference evapotranspiration times the crop coefficient for its stage (FAO-56).",
                    "ET₀ × Kc", "Rainfall × 2", "Pot size × 10", "Temperature ÷ Kc"),
            q("5 mm of water over 10 m² is…", 1,
                    "1 mm on 1 m² is 1 litre, so 5 mm × 10 m² = 50 litres.",
                    "5 L", "50 L", "500 L", "0.5 L"),
            q("A plant that is wilted early in the morning most likely…", 2,
                    "Overnight a plant should recover; morning wilting means dry soil or roots that no longer work.",
                    "Is resting", "Has too much light", "Needs water, or has damaged roots", "Is about to flower"),
            q("Which method usually loses the least water?", 3,
                    "Drip puts water at the roots with little evaporation or runoff.",
                    "A sprinkler at noon", "Flooding the bed", "Wetting the leaves in the evening", "Drip irrigation"),
        }, Exercise.WATERING, "Record a watering: Water & Irrigation → Record Watering."),

        new Lesson("HYDROPONICS", "Growing without soil", "Hydroponic education", 7, new String[][]{
            s("How hydroponics works", "Roots grow in water or in an inert medium, and a nutrient solution supplies "
                    + "everything the soil would. With no soil to soften mistakes, the solution and the oxygen at the "
                    + "roots decide success."),
            s("Common systems", "Deep water culture: roots hang in an aerated tank. NFT: a thin film of solution flows "
                    + "along channels. Drip and ebb-and-flow: a pump wets a medium such as coco or rockwool. Wick and "
                    + "Kratky systems need no pump and suit small leafy crops. Aeroponics mists bare roots; it grows fast, "
                    + "but the roots dry out within minutes if the pump stops."),
            s("pH and EC", "Keep the solution pH about 5.5 to 6.5, where nutrients stay available. EC (electrical "
                    + "conductivity) measures dissolved fertilizer: leafy greens are commonly grown around 1.0–2.0 mS/cm "
                    + "and fruiting crops around 2.0–3.5. Measure both after mixing and every few days, and adjust pH "
                    + "with small amounts of pH-up or pH-down."),
            s("The reservoir", "Plants take up water and nutrients at different rates, so the solution drifts. Top up "
                    + "between changes and replace the solution completely about every one to two weeks. Keep it dark "
                    + "and at roughly 18–24 °C: warm water holds less oxygen and favors root rot."),
            s("Roots tell the story", "Healthy roots are white or cream and firm. Brown, slimy or bad-smelling roots "
                    + "mean too little oxygen or root rot: check aeration, temperature and cleanliness."),
        }, new Question[]{
            q("A typical nutrient-solution pH range is…", 1,
                    "About 5.5–6.5, where most nutrients stay dissolved and available.",
                    "3.0–4.0", "5.5–6.5", "7.5–8.5", "Above 9"),
            q("What does EC measure?", 2,
                    "Electrical conductivity rises with the amount of dissolved fertilizer salts.",
                    "Water temperature", "Light", "Dissolved nutrients (salts)", "Dissolved oxygen"),
            q("Brown, slimy roots suggest…", 3,
                    "Healthy roots are white and firm; slime and smell point to low oxygen or root rot.",
                    "Too much light", "Perfect health", "Only a low EC", "Too little oxygen, or root rot"),
            q("Why keep the solution below about 24 °C?", 0,
                    "Warmer water holds less dissolved oxygen, and root-rot organisms thrive in it.",
                    "Warm water holds less oxygen and favors root disease", "It saves fertilizer", "pH cannot be measured above that", "Plants stop transpiring"),
        }, Exercise.RESERVOIR_EVENT, "Log a reservoir change, top-up or root check: Hydroponics → tap a system."),

        new Lesson("PESTS", "Integrated pest management", "Pest management", 6, new String[][]{
            s("What IPM is", "Integrated pest management combines several methods and uses pesticides only when needed "
                    + "and as narrowly as possible. The steps: prevent, monitor, identify, decide against a threshold, "
                    + "then act, starting with the least harmful method."),
            s("Prevention", "Healthy plants resist pests better. Rotate crop families so pests and diseases in the soil "
                    + "do not build up, choose resistant varieties, space plants for air flow, remove infected material, "
                    + "clean tools and pots, and check new plants before bringing them in."),
            s("Monitoring and identification", "Inspect plants every week, including the undersides of leaves, and use "
                    + "yellow sticky traps under cover. Identify before acting: many insects are harmless or helpful. "
                    + "Ladybirds, lacewings, hoverfly larvae and parasitic wasps eat pests."),
            s("Thresholds", "A few aphids do not justify spraying. Act when the damage would cost more than the "
                    + "treatment, or when numbers are rising fast. Recording counts over time in Pests & Diseases shows "
                    + "the trend."),
            s("Control options", "Physical: picking off, washing off with water, nets and covers. Biological: releasing "
                    + "or encouraging natural enemies. Chemical, if needed: choose the most selective product, follow "
                    + "the label exactly, respect the pre-harvest interval (the days between spraying and harvest), and "
                    + "do not spray open flowers while bees are active."),
        }, new Question[]{
            q("The first step of IPM is…", 2,
                    "Prevention comes first; pesticides are the last resort.",
                    "Spraying on a fixed schedule", "Burning the crop", "Prevention", "Doubling the fertilizer"),
            q("Why rotate crop families?", 3,
                    "Many pests and diseases attack one family and survive in the soil; rotation breaks their cycle.",
                    "To change the soil's color", "To raise pH", "Drip irrigation needs it", "So pests and diseases in the soil do not build up"),
            q("Which of these eats aphids?", 0,
                    "Ladybird adults and larvae are major aphid predators.",
                    "Ladybird larvae", "Slugs", "Spider mites", "Whiteflies"),
            q("The pre-harvest interval is…", 1,
                    "It is printed on the pesticide label and must pass before the crop is picked.",
                    "The time from sowing to harvest", "The minimum days between a pesticide application and harvest", "The space between plants", "The time between waterings"),
        }, Exercise.SCOUTING, "Record a scouting check: Pests & Diseases → Add Scouting."),

        new Lesson("HARVEST", "Harvest, storage and records", "Cultivation tutorial", 5, new String[][]{
            s("Ripeness", "Each crop has its own signs. Tomatoes picked at first color ripen well indoors; peppers can "
                    + "be picked green or left to color; lettuce is best before it bolts; root crops are ready once they "
                    + "reach a usable size. The days to maturity on a seed packet are an estimate that shifts with "
                    + "temperature."),
            s("Picking", "Harvest in the cool morning, when plants are full of water. Use clean, sharp tools, handle "
                    + "the produce gently (bruises spoil fast) and keep it in the shade."),
            s("Cooling and storage", "Most leafy and cool-season crops keep best cold (about 0–4 °C) and humid. "
                    + "Tomatoes, cucumbers, peppers and beans are damaged by cold (chilling injury) and keep better at "
                    + "about 10–13 °C. Onions need dry storage and potatoes dark storage: potatoes turn green and bitter "
                    + "in light."),
            s("Records and yield", "Weigh each harvest, including the rejected part, and record it. Yield per square "
                    + "metre and per plant, set against costs, shows which crops and locations pay. Harvest & Sales and "
                    + "Yield & Profitability calculate this from your records."),
        }, new Question[]{
            q("When is the best time of day to harvest most vegetables?", 3,
                    "In the cool morning produce is full of water and keeps longer.",
                    "The hottest part of midday", "At night in the rain", "It never matters", "The cool morning"),
            q("Which crop is damaged by storage at 2 °C?", 0,
                    "Cucumbers suffer chilling injury below about 10 °C; lettuce, carrot and spinach keep well cold.",
                    "Cucumber", "Lettuce", "Carrot", "Spinach"),
            q("Why weigh the rejected produce as well?", 1,
                    "It shows how much is lost and points to causes such as pests, splitting or late picking.",
                    "To raise the sales price", "To find losses and their causes", "It is not useful", "To change the crop's maturity date"),
            q("Potatoes stored in the light…", 2,
                    "Light turns them green and bitter (solanine); store them dark.",
                    "Keep longer", "Grow bigger", "Turn green and bitter", "Ripen faster"),
        }, Exercise.HARVEST, "Record a harvest: Harvest & Sales → Record Harvest.")
    ));

    public static Lesson find(String code) {
        for (Lesson l : ALL) if (l.code.equals(code)) return l;
        return null;
    }

    public static boolean passed(int score, int total) {
        return total > 0 && score >= Math.ceil(PASS * total - 1e-9);
    }
}
