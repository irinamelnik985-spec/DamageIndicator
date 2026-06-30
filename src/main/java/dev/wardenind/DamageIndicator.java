package dev.wardenind;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Display;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

public class DamageIndicator extends JavaPlugin implements Listener {

    private float scale;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadScale();
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("DamageIndicator включён (масштаб: " + scale + ")");
    }

    private void loadScale() {
        scale = (float) getConfig().getDouble("scale", 1.5);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!cmd.getName().equalsIgnoreCase("di")) return false;
        if (args.length == 0) {
            sender.sendMessage("§7Использование: §f/di reload §7| §f/di clear");
            return true;
        }
        if (args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("damageindicator.reload")) {
                sender.sendMessage("§cНет прав.");
                return true;
            }
            reloadConfig();
            loadScale();
            sender.sendMessage("§aDamageIndicator перезагружен. Масштаб: §f" + scale);
            return true;
        }
        if (args[0].equalsIgnoreCase("clear")) {
            if (!sender.hasPermission("damageindicator.reload")) {
                sender.sendMessage("§cНет прав.");
                return true;
            }
            int[] count = {0};
            getServer().getWorlds().forEach(world ->
                world.getEntitiesByClass(TextDisplay.class).forEach(td -> {
                    td.remove();
                    count[0]++;
                })
            );
            sender.sendMessage("§aУдалено §f" + count[0] + "§a зависших индикаторов.");
            return true;
        }
        sender.sendMessage("§7Использование: §f/di reload §7| §f/di clear");
        return true;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof LivingEntity)) return;
        double dmg = e.getFinalDamage();
        if (dmg <= 0) return;

        double yOffset = Math.max(e.getEntity().getHeight() + 0.3, 0.8);
        Location loc = e.getEntity().getLocation().clone().add(
                (Math.random() - 0.5) * 0.6,
                yOffset,
                (Math.random() - 0.5) * 0.6
        );

        TextDisplay display = (TextDisplay) loc.getWorld().spawnEntity(loc, EntityType.TEXT_DISPLAY);
        display.text(formatDamage(dmg, e.getCause()));
        display.setBillboard(Display.Billboard.CENTER);
        display.setShadowed(true);
        display.setTransformation(new Transformation(
                new Vector3f(0, 0, 0),
                new AxisAngle4f(0, 0, 0, 1),
                new Vector3f(scale, scale, scale),
                new AxisAngle4f(0, 0, 0, 1)
        ));

        new BukkitRunnable() {
            int tick = 0;
            final Location moveLoc = loc.clone();

            @Override
            public void run() {
                if (!display.isValid()) { cancel(); return; }
                tick++;
                moveLoc.add(0, 0.04, 0);
                display.teleport(moveLoc);
                if (tick >= 18) {
                    display.remove();
                    cancel();
                }
            }
        }.runTaskTimer(this, 1L, 1L);
    }

    private Component formatDamage(double dmg, EntityDamageEvent.DamageCause cause) {
        String text = dmg % 1 == 0 ? String.valueOf((int) dmg) : String.format("%.1f", dmg);
        String icon = iconFor(cause);
        TextColor color = switch (cause) {
            // Огонь и жар
            case FIRE, FIRE_TICK, LAVA, HOT_FLOOR, CAMPFIRE -> TextColor.color(0xFF6600);
            // Взрывы
            case BLOCK_EXPLOSION, ENTITY_EXPLOSION -> TextColor.color(0xFF3322);
            // Снаряды / молния
            case PROJECTILE -> TextColor.color(0xFFDD00);
            case LIGHTNING -> TextColor.color(0xFFFF66);
            // Падения и удары
            case FALL, FLY_INTO_WALL -> TextColor.color(0xAAAAAA);
            case FALLING_BLOCK -> TextColor.color(0x996633);
            // Вода / холод / сушь
            case DROWNING -> TextColor.color(0x4488FF);
            case FREEZE -> TextColor.color(0x88DDFF);
            case MELTING -> TextColor.color(0xCCEEFF);
            case DRYOUT -> TextColor.color(0xCCAA66);
            // Магия / яд / шипы
            case POISON -> TextColor.color(0x44FF44);
            case MAGIC -> TextColor.color(0xFF44FF);
            case WITHER -> TextColor.color(0x444444);
            case DRAGON_BREATH -> TextColor.color(0xCC44FF);
            case THORNS -> TextColor.color(0x88AA22);
            // Окружение
            case CONTACT -> TextColor.color(0x88CC00);
            case SUFFOCATION -> TextColor.color(0x666666);
            case CRAMMING -> TextColor.color(0x888888);
            // Голод
            case STARVATION -> TextColor.color(0xAA6622);
            // Пустота / граница мира
            case VOID -> TextColor.color(0x220044);
            case WORLD_BORDER -> TextColor.color(0xCC2222);
            // Соник буст вардена
            case SONIC_BOOM -> TextColor.color(0x3399CC);
            // Атака моба/игрока, само-урон, прочее
            case ENTITY_ATTACK, ENTITY_SWEEP_ATTACK, KILL, SUICIDE, CUSTOM -> NamedTextColor.RED;
            default -> NamedTextColor.RED;
        };
        return Component.text(icon + " " + text, color, TextDecoration.BOLD);
    }

    private String iconFor(EntityDamageEvent.DamageCause cause) {
        return switch (cause) {
            case FIRE, FIRE_TICK, LAVA, HOT_FLOOR, CAMPFIRE -> "♨";
            case BLOCK_EXPLOSION, ENTITY_EXPLOSION -> "✺";
            case PROJECTILE -> "➤";
            case LIGHTNING -> "⚡";
            case FALL -> "⬇";
            case FLY_INTO_WALL -> "〓";
            case FALLING_BLOCK -> "⬛";
            case DROWNING -> "〰";
            case FREEZE, MELTING -> "❄";
            case DRYOUT -> "☀";
            case POISON -> "☣";
            case MAGIC -> "✦";
            case DRAGON_BREATH -> "◉";
            case WITHER -> "☠";
            case THORNS -> "⚜";
            case CONTACT -> "✿";
            case SUFFOCATION -> "⬛";
            case CRAMMING -> "⊞";
            case STARVATION -> "◯";
            case VOID -> "✖";
            case WORLD_BORDER -> "⊘";
            case SONIC_BOOM -> "♪";
            case ENTITY_ATTACK, ENTITY_SWEEP_ATTACK -> "⚔";
            default -> "❤";
        };
    }
}
