.class public final Lpad7/LinkLabel;
.super Ljava/lang/Object;
.implements Lkotlin/jvm/functions/Function3;

.method public constructor <init>()V
    .locals 0
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    return-void
.end method

# Material button content receives RowScope, composer, and changed flags.
.method public final invoke(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
    .locals 36
    move-object/from16 v0, p2
    check-cast v0, Landroidx/compose/runtime/GapComposer;
    const/16 v34, 0x0
    const v35, 0x3fffe
    const-string v12, "Copy video link"
    const/4 v13, 0x0
    const-wide/16 v14, 0x0
    const-wide/16 v16, 0x0
    const/16 v18, 0x0
    const/16 v19, 0x0
    const/16 v20, 0x0
    const-wide/16 v21, 0x0
    const/16 v23, 0x0
    const/16 v24, 0x0
    const-wide/16 v25, 0x0
    const/16 v27, 0x0
    const/16 v28, 0x0
    const/16 v29, 0x0
    const/16 v30, 0x0
    const/16 v31, 0x0
    const/16 v33, 0x6
    move-object/from16 v32, v0
    invoke-static/range {v12 .. v35}, Landroidx/compose/material3/TextKt;->Text-Nvy7gAk(Ljava/lang/String;Landroidx/compose/ui/Modifier;JJLandroidx/compose/ui/text/font/FontStyle;Landroidx/compose/ui/text/font/FontWeight;Landroidx/compose/ui/text/font/FontFamily;JLandroidx/compose/ui/text/style/TextDecoration;Landroidx/compose/ui/text/style/TextAlign;JIZIILandroidx/compose/ui/text/TextStyle;Landroidx/compose/runtime/GapComposer;III)V
    sget-object v0, Lkotlin/Unit;->INSTANCE:Lkotlin/Unit;
    return-object v0
.end method
