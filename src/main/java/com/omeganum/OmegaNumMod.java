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

    /** Largest arrow count accepted by the command. Measured: 50 arrows is under a second. */
    public static final int MAX_COMMAND_ARROWS = 50;

    /** Internal operation budget for one command evaluation. */
    public static final long COMMAND_OPERATION_BUDGET = 2_000_000L;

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
                source.sendFailure(Component.literal("arrows too large (max " + MAX_COMMAND_ARROWS + ")"));
                return 0;
            }
            OmegaNum result = OmegaNum.withOperationBudget(COMMAND_OPERATION_BUDGET,
                    () -> hyper ? OmegaNum.hyper(arrows).apply(a, b) : a.arrow(arrows).apply(b));
            OmegaNum finalResult = result;
            source.sendSuccess(() -> Component.literal(finalResult.toString()), false);
            return 1;
        } catch (ArithmeticException e) {
            source.sendFailure(Component.literal("Operation too complex - try smaller numbers or fewer arrows."));
            return 0;
        } catch (StackOverflowError e) {
            source.sendFailure(Component.literal("Operation too deep - try fewer arrows or smaller numbers."));
            return 0;
        } catch (RuntimeException e) {
            source.sendFailure(Component.literal("Error: " + e.getMessage()));
            return 0;
        }
    }

    private static int runOp(CommandSourceStack source, String op, String a, String b) {
        try {
            OmegaNum x = new OmegaNum(a);
            OmegaNum y = b == null ? null : new OmegaNum(b);
            OmegaNum result = OmegaNum.withOperationBudget(COMMAND_OPERATION_BUDGET,
                    () -> computeOp(x, y, op));
            OmegaNum finalResult = result;
            source.sendSuccess(() -> Component.literal(finalResult.toString()), false);
            return 1;
        } catch (ArithmeticException e) {
            source.sendFailure(Component.literal("Operation too complex - try smaller numbers."));
            return 0;
        } catch (StackOverflowError e) {
            source.sendFailure(Component.literal("Operation too deep - try smaller numbers."));
            return 0;
        } catch (RuntimeException e) {
            source.sendFailure(Component.literal("Error: " + e.getMessage()));
            return 0;
        }
    }

    private static OmegaNum computeOp(OmegaNum x, OmegaNum y, String op) {
        switch (op) {
            case "add": return x.add(y);
            case "sub": return x.sub(y);
            case "mul": return x.mul(y);
            case "div": return x.div(y);
            case "pow": return x.pow(y);
            case "root": return x.root(y);
            case "mod": return x.mod(y);
            case "tetr": return x.tetr(y);
            case "slog": return x.slog(y);
            case "log10": return x.log10();
            case "ln": return x.ln();
            case "exp": return x.exp();
            case "sqrt": return x.sqrt();
            case "fact": return x.factorial();
            case "gamma": return x.gamma();
            case "rec": return x.rec();
            case "choose": return x.choose(y);
            case "ssqrt": return x.ssqrt();
            case "lambertw": return x.lambertw();
            case "sroot": return x.linearSroot(y);
            case "pent": return x.pent(y);
            default:
                throw new IllegalArgumentException("Unknown op: " + op
                        + " (for arrow/hyper use: /omeganum op arrow <arrows> <a> <b>)");
        }
    }
}
