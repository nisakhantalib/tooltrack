package com.nisakhantalib.tooltrack.model;

/** An operations base or workshop, for example Labuan Base (LBN). */
public class Base {
    private final int id;
    private final String code;
    private final String name;
    private final String state;

    public Base(int id, String code, String name, String state) {
        this.id = id; this.code = code; this.name = name; this.state = state;
    }

    public int getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getState() { return state; }
}
