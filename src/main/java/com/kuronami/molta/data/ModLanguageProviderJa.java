package com.kuronami.molta.data;

import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.LanguageProvider;

public class ModLanguageProviderJa extends LanguageProvider {
    public ModLanguageProviderJa(PackOutput output, String modid, String locale) {
        super(output, modid, locale);
    }

    @Override
    protected void addTranslations() {
        add("itemGroup.molta.main", "Molta");
        add("subtitles.molta.hammer_strike", "ハンマーの打撃音");
        add("subtitles.molta.valve_turn", "バルブの回転音");
        add("subtitles.molta.steam_puff", "蒸気の噴出音");
        add("subtitles.molta.boiler_burn_loop", "ボイラーの燃焼音");
        add("subtitles.molta.steam_machine_loop", "蒸気機械の作動音");
        add("subtitles.molta.blast_door_slide", "大扉の開閉音");
        add("message.molta.machine_placement_blocked", "置く場所が塞がっています");
        add("fluid.molta.steam", "蒸気");

        add(ModItems.SMITHING_HAMMER.get(), "鍛冶ハンマー");
        add(ModItems.RAW_TIN.get(), "錫の原石");
        add(ModItems.RAW_LEAD.get(), "鉛の原石");
        add(ModItems.CAST_IRON_INGOT.get(), "黒鉄インゴット");
        add(ModItems.TIN_INGOT.get(), "錫インゴット");
        add(ModItems.LEAD_INGOT.get(), "鉛インゴット");
        add(ModItems.CAST_IRON_NUGGET.get(), "黒鉄粒");
        add(ModItems.TIN_NUGGET.get(), "錫粒");
        add(ModItems.LEAD_NUGGET.get(), "鉛粒");
        add(ModItems.COPPER_NUGGET.get(), "銅粒");
        add(ModItems.CAST_IRON_DUST.get(), "黒鉄粉");
        add(ModItems.TIN_DUST.get(), "錫粉");
        add(ModItems.LEAD_DUST.get(), "鉛粉");
        add(ModItems.IRON_DUST.get(), "鉄粉");
        add(ModItems.COPPER_DUST.get(), "銅粉");
        add(ModItems.GOLD_DUST.get(), "金粉");
        add(ModItems.COAL_DUST.get(), "石炭粉");
        add(ModItems.CAST_IRON_PLATE.get(), "黒鉄板");
        add(ModItems.TIN_PLATE.get(), "錫板");
        add(ModItems.LEAD_PLATE.get(), "鉛板");
        add(ModItems.IRON_PLATE.get(), "鉄板");
        add(ModItems.COPPER_PLATE.get(), "銅板");
        add(ModItems.GOLD_PLATE.get(), "金板");
        add(ModItems.CAST_IRON_GEAR.get(), "黒鉄歯車");
        add(ModItems.TIN_GEAR.get(), "錫歯車");
        add(ModItems.LEAD_GEAR.get(), "鉛歯車");
        add(ModItems.IRON_GEAR.get(), "鉄歯車");
        add(ModItems.COPPER_GEAR.get(), "銅歯車");
        add(ModItems.STEAM_BUCKET.get(), "蒸気バケツ");
        add(ModItems.STEAM_SAVER_VALVE.get(), "省蒸気弁");
        add(ModItems.AUTO_EJECT_GEAR.get(), "自動搬出ギア");

        add(ModBlocks.TIN_ORE.get(), "錫鉱石");
        add(ModBlocks.DEEPSLATE_TIN_ORE.get(), "深層錫鉱石");
        add(ModBlocks.LEAD_ORE.get(), "鉛鉱石");
        add(ModBlocks.DEEPSLATE_LEAD_ORE.get(), "深層鉛鉱石");
        add(ModBlocks.RAW_TIN_BLOCK.get(), "錫の原石ブロック");
        add(ModBlocks.RAW_LEAD_BLOCK.get(), "鉛の原石ブロック");
        add(ModBlocks.CAST_IRON_BLOCK.get(), "黒鉄ブロック");
        add(ModBlocks.TIN_BLOCK.get(), "錫ブロック");
        add(ModBlocks.LEAD_BLOCK.get(), "鉛ブロック");
        add(ModBlocks.CAST_IRON_CASING.get(), "黒鉄筐体");
        add(ModBlocks.RIVETED_CAST_IRON_PLATE.get(), "リベット黒鉄板");
        add(ModBlocks.RIVETED_CAST_IRON_PLATE_STAIRS.get(), "リベット黒鉄板の階段");
        add(ModBlocks.RIVETED_CAST_IRON_PLATE_SLAB.get(), "リベット黒鉄板のハーフブロック");
        add(ModBlocks.RIVETED_CAST_IRON_PLATE_WALL.get(), "リベット黒鉄板の塀");
        add(ModBlocks.CAST_IRON_GRATE.get(), "黒鉄グレーチング");
        add(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS.get(), "銅縁深層岩レンガ");
        add(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_STAIRS.get(), "銅縁深層岩レンガの階段");
        add(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_SLAB.get(), "銅縁深層岩レンガのハーフブロック");
        add(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_WALL.get(), "銅縁深層岩レンガの塀");
        add(ModBlocks.DECORATIVE_CHIMNEY.get(), "装飾煙突");
        add(ModBlocks.FORGED_GLASS.get(), "鍛造ガラス");
        add(ModBlocks.STEAM_LANTERN.get(), "蒸気ランタン");
        add(ModBlocks.WATER_INTAKE.get(), "吸水口");
        add(ModBlocks.CAST_IRON_FLUID_PIPE.get(), "黒鉄流体パイプ");
        add(ModBlocks.CAST_IRON_ITEM_PIPE.get(), "黒鉄アイテムパイプ");
        add(ModBlocks.COPPER_VALVE.get(), "銅バルブ");
        add(ModBlocks.PRESSURE_GAUGE.get(), "圧力計");
        add(ModBlocks.CAST_IRON_TANK.get(), "黒鉄タンク");
        add(ModBlocks.STEAM_BOILER.get(), "蒸気ボイラー");
        add(ModBlocks.STEAM_CRUSHER.get(), "蒸気粉砕機");
        add(ModBlocks.STEAM_FURNACE.get(), "蒸気炉");
        add(ModBlocks.STEAM_ROLLER.get(), "蒸気圧延機");
        add(ModBlocks.HEAVY_BLAST_DOOR.get(), "重装甲大扉");
        add(ModBlocks.MACHINE_PART.get(), "蒸気機械");
        add(ModBlocks.BLAST_DOOR_PART.get(), "重装甲大扉");
        add(ModBlocks.COPPER_BELLOWS.get(), "銅ふいご");
        add(ModBlocks.GAUGE_DIAL.get(), "計器ダイヤル");

        add("jei.molta.crushing", "粉砕");
        add("jei.molta.steam_smelting", "蒸気精錬");
        add("jei.molta.rolling", "圧延");

        add("config.jade.plugin_molta", "Molta");
        add("config.jade.plugin_molta.title", "Molta");
        add("tooltip.molta.water", "水: %s / %s");
        add("tooltip.molta.steam", "蒸気: %s / %s");
        add("tooltip.molta.bellows", "ふいご: %s");
        add("tooltip.molta.progress", "進捗: %s");
        add("tooltip.molta.size", "サイズ: %s x %s");
        add("tooltip.molta.fluid", "流体: %s / %s");
        add("tooltip.molta.door", "%s / %s");
        add("tooltip.molta.open", "開");
        add("tooltip.molta.closed", "閉");
        add("tooltip.molta.auto", "自動");
        add("tooltip.molta.manual", "手動");

        add("advancements.molta.root.title", "Molta");
        add("advancements.molta.root.description", "黒鉄と蒸気");
        add("advancements.molta.cast_iron.title", "黒鉄インゴット");
        add("advancements.molta.cast_iron.description", "鉄と石炭");
        add("advancements.molta.tin_and_lead.title", "錫と鉛");
        add("advancements.molta.tin_and_lead.description", "錫の原石と鉛の原石");
        add("advancements.molta.water_and_pipes.title", "吸水口");
        add("advancements.molta.water_and_pipes.description", "水とパイプ");
        add("advancements.molta.variable_tank.title", "黒鉄タンク");
        add("advancements.molta.variable_tank.description", "可変タンク");
        add("advancements.molta.first_boiler.title", "蒸気ボイラー");
        add("advancements.molta.first_boiler.description", "最初の蒸気");
        add("advancements.molta.steam_crusher.title", "蒸気粉砕機");
        add("advancements.molta.steam_crusher.description", "粉砕");
        add("advancements.molta.steam_furnace.title", "蒸気炉");
        add("advancements.molta.steam_furnace.description", "蒸気精錬");
        add("advancements.molta.steam_roller.title", "蒸気圧延機");
        add("advancements.molta.steam_roller.description", "圧延");
        add("advancements.molta.heavy_blast_door.title", "重装甲大扉");
        add("advancements.molta.heavy_blast_door.description", "大扉");
    }
}
