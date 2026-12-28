package com.tonywww.jeioptimize;

import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import java.lang.reflect.Modifier;
import java.util.function.Function;
import java.util.Arrays;

public final class Tooltip269ContractTest {
    static ClassNode read(ZipFile zip, String name) {
        var path = name.replace('.', '/') + ".class";
        if (zip.getEntry(path) == null) return null;
        try (var input = zip.getInputStream(zip.getEntry(path))) {
            var c = new ClassNode();
            new ClassReader(input).accept(c,0);
            return c;
        } catch (Exception e) {throw new AssertionError(name,e);}
    }

    static void require(boolean value,String msg) {
        if (!value) throw new AssertionError(msg);
        System.out.println("PASS "+msg);
    }

    static void atomic(ZipFile jar,String name,String missing) throws Exception {
        var field = JeiOptMixinPlugin.class.getDeclaredField(name);
        field.setAccessible(true);
        var check = Arrays.stream(JeiOptMixinPlugin.class.getDeclaredMethods())
            .filter(m -> m.getName().equals("checkAtomicFeature") && Modifier.isStatic(m.getModifiers())).findFirst().orElseThrow();
        check.setAccessible(true);
        for (boolean broken : new boolean[]{false,true}) {
            Function<String, ClassNode> reader = n -> broken && n.endsWith(missing) ? null : read(jar,n);
            var result = check.invoke(null,field.get(null),reader);
            var method = result.getClass().getDeclaredMethod("compatible");
            method.setAccessible(true);
            require(((Boolean)method.invoke(result)) != broken,name+" missing="+broken+" "+result);
        }
    }

    public static void main(String[] args) throws Exception {
        try(var jei = new ZipFile(args[0]);var mek = new ZipFile(args[1])) {
            atomic(jei,"ANVIL_REPRESENTATIVE_FEATURE","$EnchantmentData");
            atomic(mek,"MEKANISM_NUTRITIONAL_FEATURE","$FluidOptionalItemOutput");
            var g=read(jei,"mezz.jei.library.plugins.vanilla.grindstone.GrindstoneRecipeMaker");
            require(JeiOptMixinPlugin.detectGrindstoneVariant(g) == JeiOptMixinPlugin.GrindstoneVariant.MODERN,"grindstone Holder target");
            g.methods.removeIf(m -> m.name.equals("canEnchant"));
            require(JeiOptMixinPlugin.detectGrindstoneVariant(g) == JeiOptMixinPlugin.GrindstoneVariant.NONE,"reject missing grindstone method");
            var grid=read(jei,"mezz.jei.gui.overlay.ingredients.IngredientGridWithNavigation");
            require(JeiOptMixinPlugin.hasDirtyGridContract(grid),"grid dirty bit");
            grid.methods.removeIf(m -> m.name.equals("markLayoutDirty"));
            require(!JeiOptMixinPlugin.hasDirtyGridContract(grid),"reject missing grid method");
            var gui=read(jei,"mezz.jei.gui.events.GuiEventHandler");
            require(JeiOptMixinPlugin.hasScreenRenderGuardContract(gui),"five screen callbacks");
            gui.methods.removeIf(m->m.name.equals("drawForScreenBackground"));
            require(!JeiOptMixinPlugin.hasScreenRenderGuardContract(gui),"reject partial render guard");
        }
    }
}
