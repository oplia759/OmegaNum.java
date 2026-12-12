package com.omeganum;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Forge entry point. Exposes the OmegaNum port as a library and provides
 * {@code /omeganum} commands for testing it in game.
 */
@Mod(OmegaNumMod.MODID)
public class OmegaNumMod {
    public static final String MODID = "omeganum";

    /**
     * Largest arrow count the in-game command will evaluate. Hyper-operations
     * grow insanely fast; without this an input like "hyper 10 1000" can lock
     * the server thread for a very long time.
     */
    public static final int MAX_COMMAND_ARROWS = 6;

    public OmegaNumMod() {
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("omeganum")
                .then(Commands.literal("parse")
                        .then(Commands.argument("value", StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    OmegaNum n = new OmegaNum(StringArgumentType.getString(ctx, "value"));
                                    ctx.getSource().sendSuccess(() -> Component.literal(n.toString()), false);
                                    return 1;
                                })))
                .then(Commands.literal("op")
                        // /omeganum op arrow <arrows> <a> <b>   (a {arrows} b)
                        .then(Commands.literal("arrow")
                                .then(Commands.argument("arrows", StringArgumentType.word())
                                        .then(Commands.argument("a", StringArgumentType.word())
                                                .then(Commands.argument("b", StringArgumentType.word())
                                                        .executes(ctx -> runArrow(ctx, false))))))
                        // /omeganum op hyper <arrows> <a> <b>   (hyperoperation)
                        .then(Commands.literal("hyper")
                                .then(Commands.argument("arrows", StringArgumentType.word())
                                        .then(Commands.argument("a", StringArgumentType.word())
                                                .then(Commands.argument("b", StringArgumentType.word())
                                                        .executes(ctx -> runArrow(ctx, true))))))
                        // /omeganum op <op> <a> [b]
                        .then(Commands.argument("op", StringArgumentType.word())
                                .then(Commands.argument("a", StringArgumentType.word())
                                        .executes(ctx -> runOp(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "op"),
                                                StringArgumentType.getString(ctx, "a"), null))
                                        .then(Commands.argument("b", StringArgumentType.word())
                                                .executes(ctx -> runOp(ctx.getSource(),
                                                        StringArgumentType.getString(ctx, "op"),
                                                        StringArgumentType.getString(ctx, "a"),
                                                        StringArgumentType.getString(ctx, "b"))))))));
    }

    private static int runArrow(CommandContext<CommandSourceStack> ctx, boolean hyper) {
        CommandSourceStack source = ctx.getSource();
        try {
            OmegaNum arrows = new OmegaNum(StringArgumentType.getString(ctx, "arrows"));
            OmegaNum a = new OmegaNum(StringArgumentType.getString(ctx, "a"));
            OmegaNum b = new OmegaNum(StringArgumentType.getString(ctx, "b"));
            if (!arrows.isInteger() || arrows.lt(OmegaNum.ZERO)) {
                source.sendFailure(Component.literal("arrows must be a non-negative integer"));
                return 0;
            }
            if (arrows.gt(MAX_COMMAND_ARROWS)) {
                source.sendFailure(Component.literal("arrows too large for in-game evaluation (max "
                        + MAX_COMMAND_ARROWS + ")"));
                return 0;
            }
            OmegaNum result = hyper
                    ? OmegaNum.hyper(arrows).apply(a, b)
                    : a.arrow(arrows).apply(b);
            OmegaNum finalResult = result;
            source.sendSuccess(() -> Component.literal(finalResult.toString()), false);
            return 1;
        } catch (RuntimeException e) {
            source.sendFailure(Component.literal("Error: " + e.getMessage()));
            return 0;
        }
    }

    private static int runOp(CommandSourceStack source, String op, String a, String b) {
        try {
            OmegaNum x = new OmegaNum(a);
            OmegaNum y = b == null ? null : new OmegaNum(b);
            OmegaNum result;
            switch (op) {
                case "add": result = x.add(y); break;
                case "sub": result = x.sub(y); break;
                case "mul": result = x.mul(y); break;
                case "div": result = x.div(y); break;
                case "pow": result = x.pow(y); break;
                case "root": result = x.root(y); break;
                case "mod": result = x.mod(y); break;
                case "tetr": result = x.tetr(y); break;
                case "slog": result = x.slog(y); break;
                case "log10": result = x.log10(); break;
                case "ln": result = x.ln(); break;
                case "exp": result = x.exp(); break;
                case "sqrt": result = x.sqrt(); break;
                case "fact": result = x.factorial(); break;
                case "gamma": result = x.gamma(); break;
                case "rec": result = x.rec(); break;
                case "choose": result = x.choose(y); break;
                case "ssqrt": result = x.ssqrt(); break;
                case "lambertw": result = x.lambertw(); break;
                case "sroot": result = x.linearSroot(y); break;
                case "pent": result = x.pent(y); break;
                default:
                    source.sendFailure(Component.literal("Unknown op: " + op
                            + " (for arrow/hyper use: /omeganum op arrow <arrows> <a> <b>)"));
                    return 0;
            }
            OmegaNum finalResult = result;
            source.sendSuccess(() -> Component.literal(finalResult.toString()), false);
            return 1;
        } catch (RuntimeException e) {
            source.sendFailure(Component.literal("Error: " + e.getMessage()));
            return 0;
        }
    }
}
