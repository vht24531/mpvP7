.class public final Lpad7/SyncRow;
.super Ljava/lang/Object;
.implements Lkotlin/jvm/functions/Function2;
.implements Lkotlin/jvm/functions/Function0;

.field private final context:Landroid/content/Context;
.field private final label:Ljava/lang/String;

.method private constructor <init>(Landroid/content/Context;Ljava/lang/String;)V
    .locals 0
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    iput-object p1, p0, Lpad7/SyncRow;->context:Landroid/content/Context;
    iput-object p2, p0, Lpad7/SyncRow;->label:Ljava/lang/String;
    return-void
.end method

.method public final invoke()Ljava/lang/Object;
    .locals 1
    iget-object v0, p0, Lpad7/SyncRow;->context:Landroid/content/Context;
    invoke-static {v0}, Lpad7/Account;->show(Landroid/content/Context;)V
    sget-object v0, Lkotlin/Unit;->INSTANCE:Lkotlin/Unit;
    return-object v0
.end method

.method public final invoke(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
    .locals 36
    move-object/from16 v0, p1
    check-cast v0, Landroidx/compose/runtime/GapComposer;
    move-object/from16 v1, p0
    const/16 v34, 0x0
    const v35, 0x3fffe
    iget-object v12, v1, Lpad7/SyncRow;->label:Ljava/lang/String;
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
    const/16 v33, 0x0
    move-object/from16 v32, v0
    invoke-static/range {v12 .. v35}, Landroidx/compose/material3/TextKt;->Text-Nvy7gAk(Ljava/lang/String;Landroidx/compose/ui/Modifier;JJLandroidx/compose/ui/text/font/FontStyle;Landroidx/compose/ui/text/font/FontWeight;Landroidx/compose/ui/text/font/FontFamily;JLandroidx/compose/ui/text/style/TextDecoration;Landroidx/compose/ui/text/style/TextAlign;JIZIILandroidx/compose/ui/text/TextStyle;Landroidx/compose/runtime/GapComposer;III)V
    sget-object v0, Lkotlin/Unit;->INSTANCE:Lkotlin/Unit;
    return-object v0
.end method

.method public static render(Landroidx/compose/runtime/GapComposer;)V
    .locals 10
    sget-object v0, Landroidx/compose/ui/platform/AndroidCompositionLocals_androidKt;->LocalContext:Landroidx/compose/runtime/StaticProvidableCompositionLocal;
    invoke-virtual {p0, v0}, Landroidx/compose/runtime/GapComposer;->consume(Landroidx/compose/runtime/ProvidableCompositionLocal;)Ljava/lang/Object;
    move-result-object v1
    check-cast v1, Landroid/content/Context;
    new-instance v0, Lpad7/SyncRow;
    const-string v2, "Stremio sync"
    invoke-direct {v0, v1, v2}, Lpad7/SyncRow;-><init>(Landroid/content/Context;Ljava/lang/String;)V
    new-instance v4, Lpad7/SyncRow;
    const-string v2, "Account and playback progress"
    invoke-direct {v4, v1, v2}, Lpad7/SyncRow;-><init>(Landroid/content/Context;Ljava/lang/String;)V
    move-object v6, v0
    const/4 v1, 0x0
    const/4 v2, 0x1
    const/4 v3, 0x0
    const/4 v5, 0x0
    move-object v7, p0
    const/4 v8, 0x0
    const/16 v9, 0x2e
    invoke-static/range {v0 .. v9}, Lme/zhanghai/compose/preference/Icons;->Preference(Lkotlin/jvm/functions/Function2;Landroidx/compose/ui/Modifier;ZLkotlin/jvm/functions/Function2;Lkotlin/jvm/functions/Function2;Lkotlin/jvm/functions/Function2;Lkotlin/jvm/functions/Function0;Landroidx/compose/runtime/GapComposer;II)V
    return-void
.end method
