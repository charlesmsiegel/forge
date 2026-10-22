package forge.assets;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.assets.AssetDescriptor;
import com.badlogic.gdx.assets.AssetLoaderParameters;
import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.assets.loaders.SynchronousAssetLoader;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.utils.Array;
import forge.Forge;
import forge.adventure.campaign.EditionPresentation;
import forge.localinstance.properties.ForgeConstants;
import forge.model.FModel;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/** Shared symbol catalog; the existing asset manager owns generated font textures. */
public final class EditionSymbols {
    private static Map<String, String> symbols;

    private EditionSymbols() { }

    public static FreeTypeFontGenerator.FreeTypeBitmapFontData fontData(String characters) {
        var data = new FreeTypeFontGenerator.FreeTypeBitmapFontData();
        // Icon fonts have no Latin x or capitals for FreeType's default metric probes.
        data.xChars = characters.toCharArray();
        data.capChars = characters.toCharArray();
        return data;
    }

    private static Map<String, String> catalog() {
        if (symbols == null) {
            Map<String, String> loaded = new HashMap<>();
            var file = Forge.getAssets().getFileHandle(ForgeConstants.COMMON_FONTS_DIR + "keyrune/symbols.properties");
            if (file.exists()) {
                try (var input = file.read()) {
                    Properties properties = new Properties();
                    properties.load(input);
                    for (String code : properties.stringPropertyNames()) {
                        loaded.put(code, new String(Character.toChars(Integer.parseInt(properties.getProperty(code), 16))));
                    }
                } catch (Exception ex) {
                    loaded.clear();
                    System.err.println("Set symbol catalog unavailable: " + ex.getMessage());
                }
            }
            symbols = Map.copyOf(loaded);
        }
        return symbols;
    }

    public static EditionPresentation.Display describe(String code) {
        String lookup = code == null ? "" : code.trim();
        return EditionPresentation.describe(code, FModel.getMagicDb().getEditions().get(lookup), catalog());
    }

    public static BitmapFont font(int size) {
        var manager = Forge.getAssets().manager();
        String key = "keyrune-display-" + size + ".symbolfont";
        if (manager.isLoaded(key, BitmapFont.class)) return manager.get(key, BitmapFont.class);
        var file = Forge.getAssets().getFileHandle(ForgeConstants.COMMON_FONTS_DIR + "keyrune/keyrune.ttf");
        if (!file.exists() || catalog().isEmpty()) return null;
        var parameters = new FreeTypeFontGenerator.FreeTypeFontParameter();
        parameters.size = size;
        parameters.characters = catalog().values().stream().distinct().sorted()
                .collect(java.util.stream.Collectors.joining());
        parameters.minFilter = Texture.TextureFilter.Linear;
        parameters.magFilter = Texture.TextureFilter.Linear;
        manager.setLoader(BitmapFont.class, ".symbolfont",
                new SynchronousAssetLoader<BitmapFont, AssetLoaderParameters<BitmapFont>>(path -> file) {
                    @Override public BitmapFont load(AssetManager assets, String name, FileHandle source,
                                                     AssetLoaderParameters<BitmapFont> ignored) {
                        var generator = new FreeTypeFontGenerator(source);
                        try {
                            return generator.generateFont(parameters, fontData(parameters.characters));
                        } finally {
                            generator.dispose();
                        }
                    }

                    @Override public Array<AssetDescriptor> getDependencies(String name, FileHandle source,
                                                                            AssetLoaderParameters<BitmapFont> ignored) {
                        return null;
                    }
                });
        manager.load(key, BitmapFont.class);
        manager.finishLoadingAsset(key);
        return manager.get(key, BitmapFont.class);
    }
}
