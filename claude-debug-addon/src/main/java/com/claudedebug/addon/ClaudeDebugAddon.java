package com.claudedebug.addon;

import com.claudedebug.addon.modules.ClaudeDebug;
import meteordevelopment.meteorclient.addons.MeteorAddon;
import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Modules;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ClaudeDebugAddon extends MeteorAddon {
    public static final Logger LOG = LoggerFactory.getLogger("ClaudeDebug");
    public static final Category CATEGORY = new Category("Claude Debug Addon");

    @Override
    public void onInitialize() {
        LOG.info("Claude Debug addon initializing...");
        Modules.get().add(new ClaudeDebug());
    }

    @Override
    public void onRegisterCategories() {
        Modules.registerCategory(CATEGORY);
    }

    @Override
    public String getPackage() {
        return "com.claudedebug.addon";
    }
}