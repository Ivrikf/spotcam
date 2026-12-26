package dev.spotcam;

/** The outline of a window. Width and height are relative to the window's size setting. */
public enum Shape {
	SQUARE(1.0F, 1.0F),
	PORTRAIT(0.87F, 1.16F),
	WIDE(4.0F / 3.0F, 0.75F),
	ROUND(1.0F, 1.0F),
	HEART(1.0F, 1.0F);

	public final float width;
	public final float height;

	Shape(final float width, final float height) {
		this.width = width;
		this.height = height;
	}

	public float aspect() {
		return this.width / this.height;
	}

	public boolean isRectangle() {
		return this != ROUND && this != HEART;
	}

	public Shape next() {
		return values()[(this.ordinal() + 1) % values().length];
	}

	/** Whether a point is inside. Both coordinates run from -1 to 1, with y pointing down. */
	public boolean contains(final double x, final double y) {
		return switch (this) {
			case ROUND -> x * x + y * y <= 1.0;
			case HEART -> {
				double hx = x * 1.16;
				double hy = -y * 1.12 + 0.13;
				double body = hx * hx + hy * hy - 1.0;
				yield body * body * body - hx * hx * hy * hy * hy <= 0.0;
			}
			default -> true;
		};
	}
}
