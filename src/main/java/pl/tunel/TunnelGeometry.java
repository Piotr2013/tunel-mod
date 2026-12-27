package pl.tunel;

/** Czysta matematyka tunelu (bez klas Minecrafta), zeby dalo sie ja testowac osobno. */
public record TunnelGeometry(int x, int y, int z, int dx, int dz, int width, int height) {
    /** d = w glab gory, w = od lewej (0..width-1), h = od podlogi (0..height-1). */
    public int blockX(int d, int w) {
        return x + dx * d - dz * (w - (width - 1) / 2);
    }

    public int blockZ(int d, int w) {
        return z + dz * d + dx * (w - (width - 1) / 2);
    }

    public int blockY(int h) {
        return y + h;
    }

    public TunnelGeometry forward(int blocks) {
        return new TunnelGeometry(x + dx * blocks, y, z + dz * blocks, dx, dz, width, height);
    }
}
