package com.muaykick.compat;

import com.muaykick.client.FiguraBridge;
import org.figuramc.figura.avatar.Avatar;
import org.figuramc.figura.entries.FiguraAPI;
import org.figuramc.figura.entries.annotations.FiguraAPIPlugin;
import org.figuramc.figura.lua.LuaWhitelist;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** โหลดโดย Figura เท่านั้น ถ้าไม่ได้ลง Figura คลาสนี้จะไม่ถูกเรียก */
@FiguraAPIPlugin
@LuaWhitelist
public class MuayFiguraPlugin implements FiguraAPI {
    private final UUID owner;

    public MuayFiguraPlugin() {
        this.owner = null;
    }

    private MuayFiguraPlugin(UUID owner) {
        this.owner = owner;
    }

    @Override
    public FiguraAPI build(Avatar avatar) {
        return new MuayFiguraPlugin(avatar.owner);
    }

    @Override
    public String getName() {
        return "muaykick";
    }

    @Override
    public Collection<Class<?>> getWhitelistedClasses() {
        return List.of(MuayFiguraPlugin.class);
    }

    @Override
    public Collection<Class<?>> getDocsClasses() {
        return List.of();
    }

    @LuaWhitelist
    public void enable() {
        FiguraBridge.enable(owner);
    }

    @LuaWhitelist
    public boolean isActive() {
        return FiguraBridge.value(owner, null) != null;
    }

    @LuaWhitelist
    public double get(String name) {
        Double v = FiguraBridge.value(owner, name);
        return v == null ? 0 : v;
    }
}
