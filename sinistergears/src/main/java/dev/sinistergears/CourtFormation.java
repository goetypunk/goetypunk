package dev.sinistergears;

import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Front slices first, each row read from the top left. The heart is the sole anchor. */
public final class CourtFormation {
    // A prepared frame can weather while the cannon builds another one. Keep the full
    // cut-copper block requirement, regardless of oxide layer or an applied wax finish.
    private static final Set<Block> CUT_COPPER = Set.of(Blocks.CUT_COPPER, Blocks.EXPOSED_CUT_COPPER,
            Blocks.WEATHERED_CUT_COPPER, Blocks.OXIDIZED_CUT_COPPER, Blocks.WAXED_CUT_COPPER,
            Blocks.WAXED_EXPOSED_CUT_COPPER, Blocks.WAXED_WEATHERED_CUT_COPPER, Blocks.WAXED_OXIDIZED_CUT_COPPER);
    public record Cell(int x, int y, int depth, Block material) {
        public boolean matches(BlockState state) {
            return state.is(material) || (material == Blocks.CUT_COPPER && CUT_COPPER.contains(state.getBlock()));
        }
        public BlockPos at(BlockPos anchor, Direction front) {
            return anchor.relative(front.getCounterClockWise(), x).above(y).relative(front.getOpposite(), depth);
        }
    }
    public record Fit(CourtFormation plan, Direction front, int matched, Cell missing) {
        public boolean complete() { return missing == null; }
    }

    private static final Map<CourtPiece,CourtFormation> ALL = load();
    public static CourtFormation of(CourtPiece piece) { return ALL.get(piece); }
    public final CourtPiece piece;
    public final List<Cell> cells;
    public final int baseY, back;

    private CourtFormation(CourtPiece piece, List<Cell> cells, int baseY, int back) {
        this.piece = piece;
        this.cells = List.copyOf(cells);
        this.baseY = baseY;
        this.back = back;
    }

    private static Map<CourtPiece,CourtFormation> load() {
        var result = new EnumMap<CourtPiece,CourtFormation>(CourtPiece.class);
        try (var stream = SinisterGears.class.getResourceAsStream("/data/sinistergears/court/formations.json");
             var reader = new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8)) {
            JsonObject data = GsonHelper.parse(reader);
            var symbols = new HashMap<Character,Block>();
            data.getAsJsonObject("palette").entrySet().forEach(entry -> {
                var id = new ResourceLocation(entry.getValue().getAsString());
                Block b = ForgeRegistries.BLOCKS.getValue(id);
                if (b == null || b == Blocks.AIR) throw new IllegalStateException("Unknown formation material " + id);
                symbols.put(entry.getKey().charAt(0), b);
            });
            for (var piece : CourtPiece.values()) {
                var slices = data.getAsJsonObject("patterns").getAsJsonArray(piece.id);
                List<Cell> raw = new ArrayList<>();
                Cell heart = null;
                int height = slices.get(0).getAsJsonArray().size();
                for (int z=0;z<slices.size();z++) {
                    var rows = slices.get(z).getAsJsonArray();
                    for (int row=0;row<height;row++) {
                        String line = rows.get(row).getAsString();
                        for (int x=0;x<line.length();x++) {
                            char code = line.charAt(x);
                            if (code == '.') continue;
                            var cell = new Cell(x, height-1-row, z, Objects.requireNonNull(symbols.get(code)));
                            if (code == 'H') {
                                if (heart != null) throw new IllegalStateException("Duplicate heart in " + piece);
                                heart = cell;
                            }
                            raw.add(cell);
                        }
                    }
                }
                var h = Objects.requireNonNull(heart);
                var anchored = raw.stream().map(c -> new Cell(c.x-h.x, c.y-h.y, c.depth-h.depth, c.material)).toList();
                result.put(piece,new CourtFormation(piece, anchored, -h.y, (slices.size()-1)/2 - h.depth));
            }
        } catch (IOException e) { throw new UncheckedIOException(e); }
        return result;
    }

    public Fit test(Level level, BlockPos heart, Direction front) {
        int count = 0;
        Cell missing = null;
        for (Cell cell : cells) {
            BlockPos pos = cell.at(heart, front);
            if (level.hasChunkAt(pos) && cell.matches(level.getBlockState(pos))) count++;
            else if (missing == null) missing = cell;
        }
        return new Fit(this, front, count, missing);
    }
    /** In guide mode we only report that plan's errors. A hidden guide permits automatic recognition. */
    public static Fit find(Level level, BlockPos heart, Direction first, CourtPiece guide) {
        Fit best = null;
        for (var piece : CourtPiece.values()) {
            if (guide != null && piece != guide) continue;
            var plan = of(piece);
            Direction front = first;
            for (int i=0;i<4;i++,front=front.getClockWise()) {
                Fit f = plan.test(level,heart,front);
                if (f.complete()) return f;
                if (best == null || f.matched * best.plan.cells.size() > best.matched * plan.cells.size()) best = f;
            }
        }
        return Objects.requireNonNull(best);
    }
}
