package com.beckytidus.girlfriendmod.city;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The bigger places around the city, each built the first time you go (from the travel menu or its command), next to
 * the city if you have one (or right where you are if not): the Vegas strip, the museum, the Hollywood hills, the New
 * York square and the bay bridge. This holds what they share: where each goes, saving where you arrive, block letters
 * for the signs, and building helpers.
 */
public final class Districts {
    /** One district: its id (the command), menu label, size (x by z), and what to say when you arrive. */
    public record Kind(String id, String label, int w, int d, String arrive, String building) {
    }

    public static final Kind VEGAS = new Kind("vegas", "🎲 Vegas strip", Vegas.W, Vegas.D,
        "The strip: casinos all the way down, the fountains, the pyramid, the big wheel, and a little wedding chapel.", "the Vegas strip");
    public static final Kind MUSEUM = new Kind("museum", "🏛 Museum", Museum.W, Museum.D,
        "The museum: dinosaurs, gems, the space hall, art and the ancient treasures. Walk her round, she loves this.", "the museum");
    public static final Kind HILLS = new Kind("hills", "🎬 Hollywood hills", Hills.W, Hills.D,
        "The hills: the big sign, the walk of stars, and the movie palace with its spotlights.", "the Hollywood hills");
    public static final Kind NEWYORK = new Kind("newyork", "🗽 New York", NewYork.W, NewYork.D,
        "New York: the big square full of screens, the tall tower, the statue, and the taxis.", "New York");
    public static final Kind BRIDGE = new Kind("bridge", "🌉 Bay bridge", Bridge.W, Bridge.D,
        "The bay bridge: drive it, or walk out to the middle for the view.", "the bay bridge");
    public static final Kind HIGHWAY = new Kind("highway", "🛣 Interchange", Interchange.W, Interchange.D,
        "The interchange: three levels of road. Streets on the ground, two highways stacked over them, ramps curving between, and parking garages in the corners.", "the highway interchange");
    public static final Kind DRIFT = new Kind("driftpark", "🏁 Drift park", DriftPark.W, DriftPark.D,
        "The drift park: a figure-eight with a bridge over the crossing, skidpads and a cone slalom. Hold the handbrake (space) into a turn.", "the drift park");
    public static final Kind DOWNTOWN = new Kind("downtown", "🏙 Downtown", Downtown.W, Downtown.D,
        "Downtown: police and fire stations, the hospital, a mall, the stadium, a hotel with a rooftop pool, the train station, the bank, a school, a church and the library.", "downtown");
    public static final Kind THEMEPARK = new Kind("themepark", "🎢 Theme park", ThemePark.W, ThemePark.D,
        "The theme park: ride the roller coaster in a minecart, then the carousel, the drop tower, the water slide, the haunted house and the bumper cars.", "the theme park");
    public static final Kind SUBURBS = new Kind("suburbs", "🏡 Suburbs", Suburbs.W, Suburbs.D,
        "The suburbs: three streets of family houses, each one different, with driveways and back yards, a park with a pond, and the corner market.", "the suburbs");
    public static final Kind INDUSTRIAL = new Kind("industrial", "🏭 Industrial park", Industrial.W, Industrial.D,
        "The industrial park: the warehouse and its loading docks, the container yard, the factory, tanks and trains, a police station, fire station and hospital, and the truck stop. Traffic lights on every corner.", "the industrial park");
    public static final Kind FARMLAND = new Kind("farmland", "🌾 Farmland", Farmland.W, Farmland.D,
        "The farmland: the red barn farm, the horse ranch, crop fields, the solar farm, the wind farm, and the little town of Harvest Hollow. Stop signs at the crossroads.", "the farmland");
    public static final Kind MALL = new Kind("mall", "🛍 The Luxe mall", LuxeMall.W, LuxeMall.D,
        "The Luxe: three floors of boutiques round a fountain (ring the bell at any counter to shop, for you or for her), a food court and a cinema, and Prestige Motors next door with a lot full of cars.", "the Luxe");
    public static final Kind SPORTS = new Kind("sports", "🏟 Sports park", SportsPark.W, SportsPark.D,
        "The sports park, every field at its real size: the stadium (football pitch and running track), American football, baseball, basketball, tennis, beach volleyball, the 50 m pool and the ice rink.", "the sports park");
    public static final Kind NEON = new Kind("neon", "🌃 Neon City", NeonCity.W, NeonCity.D,
        "Neon City: glowing streets, a skyrail overhead and a hundred towers wrapped in video screens. Come back at night~", "Neon City");
    public static final Kind CORAL = new Kind("coralbay", "🏝 Coral Bay", CoralBay.W, CoralBay.D,
        "Coral Bay: a tropical resort town on a turquoise lagoon. Pastel shops, a white beach, overwater bungalows on the pier, a Ferris wheel and a lighthouse.", "Coral Bay");
    public static final Kind SNOW = new Kind("snowpeak", "🏔 Snowpeak Village", Snowpeak.W, Snowpeak.D,
        "Snowpeak Village: a cosy ski village under a snowy mountain. Chalets, a lit-up tree, an ice rink, hot springs and a chairlift to the top.", "Snowpeak Village");
    public static final Kind GYM = new Kind("gym", "🏋 Fitness club", FitnessClub.W, FitnessClub.D,
        "The fitness club: treadmills, the weights floor, a yoga studio, the changing room and a smoothie bar. Ask her for a workout date~", "the fitness club");
    public static final Kind BROOKFIELD = new Kind("brookfield", "🏘 Brookfield", Towns.BW, Towns.BD,
        "Brookfield: a classic small town. Main street shops, the town square with its bandstand, the town hall's clock tower, a church, houses on leafy streets, and the grand public library.", "Brookfield");
    public static final Kind RIVERTON = new Kind("riverton", "🌉 Riverton", Towns.RW, Towns.RD,
        "Riverton: a city on a river. Towers along the water, bridges across it, the riverwalk, and the glass Central Library by the park.", "Riverton");
    public static final Kind ESTATES = new Kind("estates", "🏰 Crestview Estates", Estates.W, Estates.D,
        "Crestview Estates: mansions on the hill behind the gates. A glass villa with an infinity pool, a Mediterranean villa, a white-columned manor, a stone chateau and more.", "Crestview Estates");
    public static final Kind PINEHOLLOW = new Kind("pinehollow", "🌲 Pine Hollow", PineHollow.W, PineHollow.D,
        "Pine Hollow: log cabins round a lake in the pines. Docks and canoes, a campfire circle, the trading post and the fire lookout tower.", "Pine Hollow");
    public static final Kind PLAINS = new Kind("plains", "🌻 Golden Plains", GoldenPlains.W, GoldenPlains.D,
        "Golden Plains: farm country as far as you can see. Huge fields of wheat, sunflowers, pumpkins and melons, an apple orchard, farmsteads with red barns and silos, a windmill and the grain elevator.", "Golden Plains");
    public static final Kind SANDYPOINT = new Kind("sandypoint", "🏖 Sandy Point Beach", SandyPoint.W, SandyPoint.D,
        "Sandy Point Beach: a long beach of soft sand on a clear lagoon. Dunes and beach grass, umbrellas and towels, lifeguard towers, the boardwalk, a pier and the breakwater.", "Sandy Point Beach");
    public static final Kind SUNSET = new Kind("sunsetshores", "🎡 Sunset Shores", SunsetShores.W, SunsetShores.D,
        "Sunset Shores, on the north coast: the pier with its little amusement park on the end (the Ferris wheel, the coaster, the carousel and the game stalls), the long beach, the palm-lined Strand, beachfront mansions, and the lighthouse out on the point.", "Sunset Shores");
    public static final Kind HARBOR = new Kind("harbor", "⚓ West Harbor", Harbor.W, Harbor.D,
        "West Harbor, on the west coast: fishing boats tied up at the docks, the Fish Market and The Catch, the cruise ship alongside the terminal, and beaches either side.", "West Harbor");
    public static final Kind AZURE = new Kind("isla_azure", "🏛 Isla Azure", IslandTown.W, IslandTown.D,
        "Isla Azure, out at sea: a whitewashed island town. Blue domes, flowers over the walls, the church on the square and the windmills on the hill.", "Isla Azure");
    public static final Kind PALMCAY = new Kind("palmcay", "🌴 Palm Cay", IslandTown.W, IslandTown.D,
        "Palm Cay, out at sea: a tropical island town in pastel colours, palms everywhere, and the resort on the square with its pool and tiki bar.", "Palm Cay");
    public static final Kind OUTLETS = new Kind("outlets", "🛍 Sunrise Outlets", OutletMall.W, OutletMall.D,
        "Sunrise Outlets: a huge outlet mall, one long loop of shops under a skylight in six colourful neighbourhoods, a 30-screen cinema, an arcade with bowling, the sports store and the home store, the food court under a glass dome, and parking as far as you can see.", "Sunrise Outlets");
    public static final Kind LA = new Kind("losangeles", "🌴 Los Angeles", LosAngeles.W, LosAngeles.D,
        "Los Angeles: the observatory up in the hills, Hollywood Boulevard's stars and movie palaces, the billboards on Sunset, Beverly Hills' shops and mansions, the Venice canals, downtown's towers (City Hall, the steel concert hall, the arena, Union Station), Echo Park, the ballpark, the concrete river and the freeways on legs. Palms down every street.", "Los Angeles");
    public static final Kind RACEWAY = new Kind("raceway", "🏁 Apex Raceway", Raceway.W, Raceway.D,
        "Apex Raceway: a real race circuit. The grid and the start lights on the main straight, a hairpin, a chicane and fast sweepers, kerbs, gravel traps and tyre walls; the pit lane and twelve garages with a race car in each, the control tower and the podium, the haulers in the paddock and the grandstands.", "Apex Raceway");
    /** Places added on 2 December (more cities and things all around): on the countryside towns' ring. */
    public static final Kind DUSTWATER = new Kind("dustwater", "🌵 Dustwater", DesertTown.W, DesertTown.D,
        "Dustwater: an old desert road town. The Moonlight Diner, the Stardust Motel and its pool, the gas station, the saloon and the general store, the little mission with its bell, adobe houses, the water tower, a windpump, and the drive-in theatre. Red rock buttes all round.", "Dustwater");
    public static final Kind ALTENBURG = new Kind("altenburg", "🏰 Altenburg", OldTown.W, OldTown.D,
        "Altenburg: an old walled town. Towers and gatehouses round the walls, timber-framed houses on cobbled lanes, the market square and its fountain, the two-spired cathedral, the river with its stone bridge and mill wheel, and the castle on the hill.", "Altenburg");
    public static final Kind OAKRIDGE = new Kind("oakridge", "🎓 Oakridge", CollegeTown.W, CollegeTown.D,
        "Oakridge: a college town. The quad under old oaks, red-brick halls with white columns, the clock tower, the domed library, the dorms, the football stadium, and main street's coffee shops, bookstore and pizza place.", "Oakridge");
    public static final Kind[] MORE = {OUTLETS, RACEWAY, DUSTWATER, ALTENBURG, OAKRIDGE};
    /** The big new ones, out on the far ring with the World Tour (they need the room). */
    public static final Kind[] MORE_FAR = {LA};
    /** The coast: the places on the shore, and the island towns out at sea. */
    public static final Kind[] COAST = {SUNSET, HARBOR, AZURE, PALMCAY};
    /** The countryside towns: a ring of their own between the districts and the World Tour. */
    public static final Kind[] TOWNS = {BROOKFIELD, RIVERTON, ESTATES, PINEHOLLOW, PLAINS, SANDYPOINT};
    /** Smaller places added later, each in a gap of its own (so nothing already built moves). */
    public static final Kind[] EXTRA = {GYM};
    /** The big ones out on the far ring of the spread-out world, each in a gap of its own. */
    public static final Kind[] FAR = {NEON, CORAL, SNOW};
    public static final Kind[] ALL = {VEGAS, MUSEUM, HILLS, NEWYORK, BRIDGE, HIGHWAY, DRIFT, DOWNTOWN, THEMEPARK, SUBURBS, INDUSTRIAL, FARMLAND, MALL, SPORTS};

    /** The World Tour's mini cities (their own menu: K, then 🌍 World Tour). */
    public static final Kind[] TOUR = tourKinds();

    private static Kind[] tourKinds() {
        Kind[] out = new Kind[WorldTour.CITIES.size()];
        for (int i = 0; i < out.length; i++) {
            WorldTour.City c = WorldTour.CITIES.get(i);
            out[i] = new Kind(c.id(), c.label(), c.w(), c.d(), c.about() + " Ring the bell on a camera at any photo spot for a postcard of you two.", c.place());
        }
        return out;
    }

    /** Every district and every World Tour city. */
    public static Kind[] everything() {
        Kind[] out = java.util.Arrays.copyOf(ALL, ALL.length + TOUR.length + FAR.length + EXTRA.length + TOWNS.length + COAST.length + MORE.length + MORE_FAR.length);
        System.arraycopy(TOUR, 0, out, ALL.length, TOUR.length);
        System.arraycopy(FAR, 0, out, ALL.length + TOUR.length, FAR.length);
        System.arraycopy(EXTRA, 0, out, ALL.length + TOUR.length + FAR.length, EXTRA.length);
        System.arraycopy(TOWNS, 0, out, ALL.length + TOUR.length + FAR.length + EXTRA.length, TOWNS.length);
        System.arraycopy(COAST, 0, out, ALL.length + TOUR.length + FAR.length + EXTRA.length + TOWNS.length, COAST.length);
        System.arraycopy(MORE, 0, out, ALL.length + TOUR.length + FAR.length + EXTRA.length + TOWNS.length + COAST.length, MORE.length);
        System.arraycopy(MORE_FAR, 0, out, ALL.length + TOUR.length + FAR.length + EXTRA.length + TOWNS.length + COAST.length + MORE.length, MORE_FAR.length);
        return out;
    }

    public static Kind kind(String id) {
        for (Kind k : everything()) if (k.id().equals(id)) return k;
        return null;
    }

    private Districts() {
    }

    // ---------------------------------------------------------------- where they go

    /** The north-west corner for a district: a fixed spot round the city, or in front of you. */
    public static BlockPos originFor(ServerPlayer p, Kind k) {
        var place = CityLife.place(p.level().getServer());
        if (place != null && place.span() > 0 && p.level().dimension().toString().replace(' ', '_').equals(place.dim())) {
            int x0 = place.x0(), z0 = place.z0(), s = place.span(), g = place.ground();
            // a world with everything in it: spread out wide, joined by highways
            BlockPos spread = WorldMap.spreadOrigin(p.level().getServer(), k);
            if (spread != null) return spread;
            return nearCity(k.id(), x0, z0, s, g);
        }
        return inFront(p, k);
    }

    /**
     * Where a place goes on a small map (a city, without the spread-out world): each has its own spot round the city,
     * none on top of another (LogicTest checks every pair).
     */
    public static BlockPos nearCity(String id, int x0, int z0, int s, int g) {
        {
            return switch (id) {
                case "vegas" -> new BlockPos(x0 - 10, g, z0 + s + 50 + AirportBuilder.D + 30); // south of the city (past the airport)
                case "museum" -> new BlockPos(x0 + s + 40, g, z0 - Museum.D - 30);  // north-east, past the beach
                case "hills" -> new BlockPos(x0 - 10, g, z0 - Hills.D - 40);        // north
                case "newyork" -> new BlockPos(x0 - NewYork.W - 50, g, z0 + s / 2 - NewYork.D / 2); // west
                case "highway" -> new BlockPos(x0 - Interchange.W - 30, g, z0 - Interchange.D - 50); // north-west
                case "industrial" -> new BlockPos(x0 + s + 440, g, z0 - 200);       // far east
                case "farmland" -> new BlockPos(x0 + s + 440, g, z0 + 160);          // far east, south of the industrial park
                case "mall" -> new BlockPos(x0 + s + 440, g, z0 + 160 + Farmland.D + 40); // far east, south of the farmland
                case "sports" -> new BlockPos(x0 + s + 440 + Industrial.W + 60, g, z0 - 200); // far east, past the industrial park
                case "suburbs" -> new BlockPos(x0 - NewYork.W - 130 - Suburbs.W, g, z0 + s / 2 + Downtown.D / 2 + 40); // south-west, past downtown
                case "themepark" -> new BlockPos(x0, g, z0 - Hills.D - 100 - ThemePark.D); // north, past the hills
                case "driftpark" -> new BlockPos(x0 + s + 220, g, z0 - 40);         // east, past the beach and the museum
                case "downtown" -> new BlockPos(x0 - NewYork.W - 130 - Downtown.W, g, z0 + s / 2 - Downtown.D / 2); // west, past New York
                case "bridge" -> new BlockPos(x0 + s + 40, g, z0 + s + 240);         // south-east (past the airport)
                case "neon" -> new BlockPos(x0 - 200, g, z0 + s + 50 + AirportBuilder.D + 30 + Vegas.D + 200); // far south, past Vegas
                case "coralbay" -> new BlockPos(x0 + s + 1100, g, z0 + s + 600);  // far south-east, by itself (clear of the World Tour's grid)
                case "snowpeak" -> new BlockPos(x0 - 1400, g, z0 - 900);          // far north-west
                case "gym" -> new BlockPos(x0 + s + 40, g, z0 - Museum.D - 30 - 40 - FitnessClub.D); // north-east, past the museum
                // the countryside towns, out past everything else on a small map: a row far to the south-west
                case "brookfield" -> new BlockPos(x0 - 2600, g, z0 + 1400);
                case "riverton" -> new BlockPos(x0 - 2100, g, z0 + 1400);
                case "estates" -> new BlockPos(x0 - 1560, g, z0 + 1400);
                case "pinehollow" -> new BlockPos(x0 - 1040, g, z0 + 1400);
                case "plains" -> new BlockPos(x0 - 2600, g, z0 + 1900);
                case "sandypoint" -> new BlockPos(x0 - 1860, g, z0 + 1900);
                // the coast, on a small map: further out again, each with its own stretch of sea
                case "sunsetshores" -> new BlockPos(x0 - 1000, g, z0 - 2600);
                case "harbor" -> new BlockPos(x0 - 3800, g, z0 - 600);
                case "isla_azure" -> new BlockPos(x0 - 3800, g, z0 + 2600);
                case "palmcay" -> new BlockPos(x0 - 3200, g, z0 + 2600);
                // the newer places: the outlets, the raceway and the three towns far to the north-east (north of the World
                // Tour's grid), Los Angeles far to the north on its own
                case "outlets" -> new BlockPos(x0 + s + 1400, g, z0 - 2100);
                case "raceway" -> new BlockPos(x0 + s + 2300, g, z0 - 2200);
                case "dustwater" -> new BlockPos(x0 + s + 1400, g, z0 - 2800);
                case "altenburg" -> new BlockPos(x0 + s + 2100, g, z0 - 2800);
                case "oakridge" -> new BlockPos(x0 + s + 2800, g, z0 - 2800);
                case "losangeles" -> new BlockPos(x0 - 700, g, z0 - 4600);
                default -> WorldTour.city(id) != null ? WorldTour.slot(x0, z0, s, g, id) // the World Tour: a grid far to the east
                    : new BlockPos(x0 + s + 40, g, z0 + s + 240);              // the bridge: south-east (past the airport)
            };
        }
    }

    private static BlockPos inFront(ServerPlayer p, Kind k) {
        // no city: in front of you, but never on top of a place you've already built (it would be flattened): moved
        // along east, past anything in the way, with a gap of 40 between
        BlockPos at = p.blockPosition();
        BlockPos o = new BlockPos(at.getX() - k.w() / 2, at.getY(), at.getZ() + 4);
        MinecraftServer server = p.level().getServer();
        Kind[] every = everything();
        for (int tries = 0; tries < every.length + 2; tries++) {
            int pushTo = Integer.MIN_VALUE;
            for (Kind other : every) {
                if (other == k) continue;
                BlockPos q = origin(server, other.id());
                if (q == null) continue;
                boolean clash = o.getX() < q.getX() + other.w() + 40 && q.getX() < o.getX() + k.w() + 40
                    && o.getZ() < q.getZ() + other.d() + 40 && q.getZ() < o.getZ() + k.d() + 40;
                if (clash) pushTo = Math.max(pushTo, q.getX() + other.w() + 40);
            }
            if (pushTo == Integer.MIN_VALUE) break;
            o = new BlockPos(pushTo, o.getY(), o.getZ());
        }
        return o;
    }

    // ---------------------------------------------------------------- saving the arrival spot

    private static Path file(MinecraftServer server, String id) {
        return server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("girlfriend_" + id + ".txt");
    }

    /** Saves where you arrive (x y z yaw) and the district's corner. */
    static void save(ServerLevel level, String id, BlockPos spawn, float yaw, BlockPos origin) {
        try {
            CACHE.remove(id);
            Files.writeString(file(level.getServer(), id), spawn.getX() + " " + spawn.getY() + " " + spawn.getZ() + " " + yaw + " "
                + origin.getX() + " " + origin.getY() + " " + origin.getZ());
        } catch (Exception ignored) {
        }
    }

    /** Where you arrive, or null if it isn't built. */
    public static BlockPos load(MinecraftServer server, String id) {
        float[] v = raw(server, id);
        return v == null ? null : new BlockPos((int) v[0], (int) v[1], (int) v[2]);
    }

    public static float yaw(MinecraftServer server, String id) {
        float[] v = raw(server, id);
        return v == null ? 0 : v[3];
    }

    /** The district's corner (ground level), or null. */
    public static BlockPos origin(MinecraftServer server, String id) {
        float[] v = raw(server, id);
        return v == null || v.length < 7 ? null : new BlockPos((int) v[4], (int) v[5], (int) v[6]);
    }

    /** Read once per world (the server asks often: the fountains, the museum, the travel menu). */
    private static final java.util.Map<String, float[]> CACHE = new java.util.HashMap<>();
    private static Path cacheRoot;

    private static float[] raw(MinecraftServer server, String id) {
        Path root = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
        if (!root.equals(cacheRoot)) {
            cacheRoot = root;
            CACHE.clear();
        }
        float[] c = CACHE.get(id);
        if (c != null) return c.length == 0 ? null : c;
        float[] v;
        try {
            String[] p = Files.readString(file(server, id)).trim().split("\\s+");
            v = new float[p.length];
            for (int i = 0; i < p.length; i++) v[i] = Float.parseFloat(p[i]);
        } catch (Exception e) {
            v = new float[0];
        }
        CACHE.put(id, v);
        return v.length == 0 ? null : v;
    }

    /** Forget what was read (after a file changes underneath, e.g. in tests). */
    public static void reload() {
        CACHE.clear();
    }

    /** Builds one (progress to you, then it takes you there). */
    public static void build(ServerLevel level, ServerPlayer p, Kind k, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        switch (k.id()) {
            case "vegas" -> Vegas.build(level, p, origin, progress, done);
            case "museum" -> Museum.build(level, p, origin, progress, done);
            case "hills" -> Hills.build(level, p, origin, progress, done);
            case "newyork" -> NewYork.build(level, p, origin, progress, done);
            case "highway" -> Interchange.build(level, p, origin, progress, done);
            case "driftpark" -> DriftPark.build(level, p, origin, progress, done);
            case "downtown" -> Downtown.build(level, p, origin, progress, done);
            case "themepark" -> ThemePark.build(level, p, origin, progress, done);
            case "suburbs" -> Suburbs.build(level, p, origin, progress, done);
            case "industrial" -> Industrial.build(level, p, origin, progress, done);
            case "farmland" -> Farmland.build(level, p, origin, progress, done);
            case "mall" -> LuxeMall.build(level, p, origin, progress, done);
            case "sports" -> SportsPark.build(level, p, origin, progress, done);
            case "bridge" -> Bridge.build(level, p, origin, progress, done);
            case "neon" -> NeonCity.build(level, p, origin, progress, done);
            case "coralbay" -> CoralBay.build(level, p, origin, progress, done);
            case "snowpeak" -> Snowpeak.build(level, p, origin, progress, done);
            case "gym" -> FitnessClub.build(level, p, origin, progress, done);
            case "brookfield" -> Towns.buildBrookfield(level, p, origin, progress, done);
            case "riverton" -> Towns.buildRiverton(level, p, origin, progress, done);
            case "estates" -> Estates.build(level, p, origin, progress, done);
            case "pinehollow" -> PineHollow.build(level, p, origin, progress, done);
            case "plains" -> GoldenPlains.build(level, p, origin, progress, done);
            case "sandypoint" -> SandyPoint.build(level, p, origin, progress, done);
            case "sunsetshores" -> SunsetShores.build(level, p, origin, progress, done);
            case "harbor" -> Harbor.build(level, p, origin, progress, done);
            case "isla_azure", "palmcay" -> IslandTown.build(level, p, k.id(), origin, progress, done);
            case "outlets" -> OutletMall.build(level, p, origin, progress, done);
            case "raceway" -> Raceway.build(level, p, origin, progress, done);
            case "dustwater" -> DesertTown.build(level, p, origin, progress, done);
            case "altenburg" -> OldTown.build(level, p, origin, progress, done);
            case "oakridge" -> CollegeTown.build(level, p, origin, progress, done);
            case "losangeles" -> LosAngeles.build(level, p, origin, progress, done);
            default -> {
                WorldTour.City c = WorldTour.city(k.id());
                if (c != null) WorldTour.build(level, p, c, origin, progress, done);
            }
        }
    }

    // ---------------------------------------------------------------- building helpers

    static BlockState mc(String n) {
        return CityBuilder.mc(n);
    }

    /** A block with properties: "name[key=value,...]" (unknown keys or values are left as they are). */
    static BlockState state(String spec) {
        int i = spec.indexOf('[');
        if (i < 0) return mc(spec);
        BlockState s = mc(spec.substring(0, i));
        for (String kv : spec.substring(i + 1, spec.length() - 1).split(",")) {
            String[] p = kv.split("=");
            if (p.length != 2) continue;
            var prop = s.getBlock().getStateDefinition().getProperty(p[0]);
            if (prop != null) s = withValue(s, prop, p[1]);
        }
        return s;
    }

    private static <T extends Comparable<T>> BlockState withValue(BlockState s, net.minecraft.world.level.block.state.properties.Property<T> prop, String v) {
        return prop.getValue(v).map(x -> s.setValue(prop, x)).orElse(s);
    }

    static BlockState mod(String n) {
        return CityBuilder.mod(n);
    }

    /** The ground level for a district: the city's, or the surface in the middle of where it goes. */
    static int ground(ServerLevel level, BlockPos origin, int w, int d) {
        var place = CityLife.place(level.getServer());
        if (place != null && place.span() > 0 && Math.abs(origin.getY() - place.ground()) < 2) return place.ground();
        level.getChunk((origin.getX() + w / 2) >> 4, (origin.getZ() + d / 2) >> 4);
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, origin.getX() + w / 2, origin.getZ() + d / 2) - 1;
    }

    /** Steps that flatten the whole footprint: clear the air above (up to {@code clear} high) and lay {@code top} at ground level, in 16-wide stripes. */
    static void flatten(List<Consumer<BuildQueue.Builder>> steps, ServerLevel level, int x0, int z0, int w, int d, int g, int clear, BlockState top) {
        for (int sx = 0; sx < w; sx += 16) {
            int a = sx;
            steps.add(b -> {
                for (int x = x0 + a; x < x0 + Math.min(w, a + 16); x++) {
                    for (int z = z0; z < z0 + d; z++) {
                        level.getChunk(x >> 4, z >> 4);
                        int topY = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                        for (int y = g + 1; y <= Math.min(g + clear, Math.max(topY, g + 1)); y++) if (!level.getBlockState(new BlockPos(x, y, z)).isAir()) b.set(x, y, z, CityBuilder.AIR);
                        b.set(x, g, z, top);
                        for (int y = Math.max(g - 3, level.getMinY() + 1); y < g; y++) if (level.getBlockState(new BlockPos(x, y, z)).isAir() || !level.getFluidState(new BlockPos(x, y, z)).isEmpty())
                            b.set(x, y, z, mc("dirt"));
                    }
                }
            });
        }
    }

    static void box(BuildQueue.Builder b, int x0, int y0, int z0, int x1, int y1, int z1, BlockState st) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++)
            for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++)
                for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) b.set(x, y, z, st);
    }

    /** A hollow shell: walls only (floor and roof left to the caller). */
    static void walls(BuildQueue.Builder b, int x0, int y0, int z0, int x1, int y1, int z1, BlockState st) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                b.set(x, y, z0, st);
                b.set(x, y, z1, st);
            }
            for (int z = z0; z <= z1; z++) {
                b.set(x0, y, z, st);
                b.set(x1, y, z, st);
            }
        }
    }

    /** A palm tree: a slightly leaning trunk and a crown of drooping leaves. */
    static void palm(BuildQueue.Builder b, int x, int g, int z, int h) {
        BlockState trunk = mc("stripped_jungle_log"), leaf = CityBuilder.leaves("jungle_leaves");
        for (int y = 1; y <= h; y++) b.set(x + (y > h - 2 ? 1 : 0), g + y, z, trunk);
        int tx = x + 1, ty = g + h + 1;
        b.set(tx, ty, z, leaf);
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            for (int k = 1; k <= 3; k++) b.set(tx + d[0] * k, ty - (k == 3 ? 1 : 0), z + d[1] * k, leaf);
        }
        for (int[] d : new int[][]{{1, 1}, {-1, 1}, {1, -1}, {-1, -1}}) {
            b.set(tx + d[0], ty, z + d[1], leaf);
            b.set(tx + d[0] * 2, ty - 1, z + d[1] * 2, leaf);
        }
    }

    // ---------------------------------------------------------------- block letters for signs

    /** 3 wide, 5 high. */
    private static final String[] FONT = {
        "A111101111101101", "B110101110101110", "C111100100100111", "D110101101101110", "E111100110100111", "F111100110100100",
        "G111100101101111", "H101101111101101", "I111010010010111", "J001001001101111", "K101101110101101", "L100100100100111",
        "M1000111011101011000110001", "N110101101101101", "O111101101101111", "P111101111100100", "Q111101101111001", "R111101110101101",
        "S111100111001111", "T111010010010010", "U101101101101111", "V101101101101010", "W1000110001101011101110001", "X101101010101101",
        "Y1000101010001000010000100", "Z111001010100111", "0111101101101111", "1010110010010111", "2111001111100111", "3111001111001111",
        "4101101111001001", "5111100111001111", "6111100111101111", "7111001001001001", "8111101111101111", "9111101111001111",
        "!010010010000010", "&010101010101011", "'010010000000000", "-000000111000000", ".000000000000010", "♥000101111111010"};

    private static String glyph(char c) {
        c = Character.toUpperCase(c);
        for (String f : FONT) if (f.charAt(0) == c) return f.substring(1);
        return null;
    }

    /** Letters are 3 wide (M and W are 5), 5 high. */
    private static int glyphW(String gl) {
        return gl == null ? 3 : gl.length() / 5;
    }

    /** For the tests: how wide text is in blocks at scale 1. */
    public static int textWidthForTests(String text) {
        return textWidth(text, 1);
    }

    /** How many blocks wide some text is at a scale. */
    static int textWidth(String text, int scale) {
        if (text.isEmpty()) return 0;
        int cols = 0;
        for (char ch : text.toCharArray()) cols += glyphW(glyph(ch)) + 1;
        return cols * scale - scale;
    }

    /**
     * Text in blocks on a wall: the top-left of the first letter at (x, top, z), reading toward {@code right}, each pixel
     * {@code scale} blocks. Spaces are a letter wide.
     */
    static void text(BuildQueue.Builder b, String text, int x, int top, int z, Direction right, int scale, BlockState st) {
        int col = 0;
        for (char ch : text.toCharArray()) {
            String gl = glyph(ch);
            int gw = glyphW(gl);
            if (gl != null) {
                for (int row = 0; row < 5; row++)
                    for (int c = 0; c < gw; c++)
                        if (gl.charAt(row * gw + c) == '1')
                            for (int sx = 0; sx < scale; sx++)
                                for (int sy = 0; sy < scale; sy++) {
                                    int along = (col + c) * scale + sx;
                                    b.set(x + right.getStepX() * along, top - row * scale - sy, z + right.getStepZ() * along, st);
                                }
            }
            col += gw + 1;
        }
    }

    /**
     * Text on a sign that faces {@code facing} (so it reads left to right for someone looking at it), centred on
     * {@code centre} along the sign, its top row at {@code top}, standing on the plane {@code plane} (a z for signs facing
     * north or south, an x for east or west).
     */
    static void sign(BuildQueue.Builder b, String text, int centre, int top, int plane, Direction facing, int scale, BlockState st) {
        Direction right = facing.getCounterClockWise();
        int half = textWidth(text, scale) / 2;
        boolean ns = facing.getAxis() == Direction.Axis.Z;
        int start = centre - half * (ns ? right.getStepX() : right.getStepZ());
        if (ns) text(b, text, start, top, plane, right, scale, st);
        else text(b, text, plane, top, start, right, scale, st);
    }

    /** Text lying flat on the ground (read from the south), top-left at (x, y, z). */
    static void textFlat(BuildQueue.Builder b, String text, int x, int y, int z, int scale, BlockState st) {
        int col = 0;
        for (char ch : text.toCharArray()) {
            String gl = glyph(ch);
            int gw = glyphW(gl);
            if (gl != null) {
                for (int row = 0; row < 5; row++)
                    for (int c = 0; c < gw; c++)
                        if (gl.charAt(row * gw + c) == '1')
                            for (int sx = 0; sx < scale; sx++)
                                for (int sz = 0; sz < scale; sz++) b.set(x + (col + c) * scale + sx, y, z + row * scale + sz, st);
            }
            col += gw + 1;
        }
    }

    /** Places mod furniture like a player would (so it all works): {x, y, z, facing3D, on(0 floor / 1 top / 2 wall)} each. */
    static int furnish(ServerLevel level, ServerPlayer p, List<int[]> spots, List<String> ids) {
        if (p == null || p.isRemoved() || spots.isEmpty()) return 0; // (you left before it finished: it's built, just without the furniture)
        try {
            return com.beckytidus.girlfriendmod.util.DreamHouse.placeLikePlayer(level, p, spots, ids);
        } catch (RuntimeException e) {
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.warn("[districts] furnishing failed", e);
            return 0;
        }
    }

    static final class Kit {
        final List<int[]> spots = new ArrayList<>();
        final List<String> ids = new ArrayList<>();

        void add(int x, int y, int z, Direction face, String id) {
            spots.add(new int[]{x, y, z, face.get3DDataValue(), 0});
            ids.add(id);
        }

        void wall(int x, int y, int z, Direction face, String id) {
            spots.add(new int[]{x, y, z, face.get3DDataValue(), 2});
            ids.add(id);
        }
    }
}
