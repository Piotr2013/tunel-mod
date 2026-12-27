package pl.datacenter;

import net.minecraft.util.StringRepresentable;

public enum Status implements StringRepresentable {
    OFF("wylaczony"), ON("dziala"), BROKEN("awaria");

    private final String name;

    Status(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
