package dev.spotcam.gui;

import dev.spotcam.Shape;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Cuts windows into pixel shapes. A shape becomes a short list of rectangles, which is all the game's GUI can draw. */
final class ShapeMask {
	private static final int MAX_CACHED = 24;
	private static final Map<Key, ShapeMask> CACHE = new LinkedHashMap<>(16, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(final Map.Entry<Key, ShapeMask> eldest) {
			return this.size() > MAX_CACHED;
		}
	};

	private record Key(Shape shape, int width, int height) {
	}

	/** A rectangle relative to the window's top left corner. */
	record Box(int x, int y, int width, int height) {
	}

	/** A coloured piece of the frame. The band runs from 0 (dark line at the picture) to 3 (dark line outside). */
	record Edge(Box box, int band, boolean upper) {
	}

	final List<Box> inside;
	final List<Box> outside;
	final List<Edge> frame;

	private ShapeMask(final Shape shape, final int width, final int height) {
		if (shape.isRectangle()) {
			this.inside = List.of(new Box(0, 0, width, height));
			this.outside = List.of();
			this.frame = List.of();
			return;
		}

		int[][] cells = new int[height][width];
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				cells[y][x] = shape.contains((2.0 * x + 1.0) / width - 1.0, (2.0 * y + 1.0) / height - 1.0) ? 1 : 0;
			}
		}

		this.inside = boxes(cells, 1);
		this.outside = boxes(cells, 0);
		this.frame = edges(cells, width, height);
	}

	static ShapeMask of(final Shape shape, final int width, final int height) {
		return CACHE.computeIfAbsent(new Key(shape, width, height), key -> new ShapeMask(shape, width, height));
	}

	/** Grows the shape outwards one pixel at a time, giving each ring its own band. */
	private static List<Edge> edges(final int[][] cells, final int width, final int height) {
		int pad = Look.FRAME;
		int[][] grid = new int[height + 2 * pad][width + 2 * pad];
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				grid[y + pad][x + pad] = cells[y][x];
			}
		}

		for (int band = 0; band < pad; band++) {
			int[][] before = Arrays.stream(grid).map(int[]::clone).toArray(int[][]::new);
			for (int y = 0; y < grid.length; y++) {
				for (int x = 0; x < grid[y].length; x++) {
					boolean touches = x > 0 && before[y][x - 1] != 0
						|| x < grid[y].length - 1 && before[y][x + 1] != 0
						|| y > 0 && before[y - 1][x] != 0
						|| y < grid.length - 1 && before[y + 1][x] != 0;
					if (before[y][x] == 0 && touches) {
						grid[y][x] = band + 2;
					}
				}
			}
		}

		List<Edge> edges = new ArrayList<>();
		for (int band = 0; band < pad; band++) {
			for (Box box : boxes(grid, band + 2)) {
				edges.add(new Edge(new Box(box.x - pad, box.y - pad, box.width, box.height), band, box.y + box.height / 2 < grid.length / 2));
			}
		}

		return List.copyOf(edges);
	}

	/** Covers all cells of one value with rectangles: runs along a row, joined with equal runs below. */
	private static List<Box> boxes(final int[][] cells, final int value) {
		List<Box> done = new ArrayList<>();
		Map<Long, Box> open = new LinkedHashMap<>();
		for (int y = 0; y <= cells.length; y++) {
			Map<Long, Box> next = new LinkedHashMap<>();
			if (y < cells.length) {
				for (int x = 0; x < cells[y].length; x++) {
					if (cells[y][x] == value) {
						int start = x;
						while (x < cells[y].length && cells[y][x] == value) x++;
						long key = (long)start << 32 | x;
						Box above = open.remove(key);
						next.put(key, above == null ? new Box(start, y, x - start, 1) : new Box(start, above.y, x - start, above.height + 1));
					}
				}
			}

			done.addAll(open.values());
			open = next;
		}

		return List.copyOf(done);
	}
}
