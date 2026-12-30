.class public final Lpad7/LinkRow;
.super Ljava/lang/Object;
.implements Lkotlin/jvm/functions/Function0;

.field private final context:Landroid/content/Context;

.method private constructor <init>(Landroid/content/Context;)V
    .locals 0
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    iput-object p1, p0, Lpad7/LinkRow;->context:Landroid/content/Context;
    return-void
.end method

.method public final invoke()Ljava/lang/Object;
    .locals 1
    iget-object v0, p0, Lpad7/LinkRow;->context:Landroid/content/Context;
    invoke-static {v0}, Lpad7/VideoLink;->copy(Landroid/content/Context;)V
    sget-object v0, Lkotlin/Unit;->INSTANCE:Lkotlin/Unit;
    return-object v0
.end method

.method public static render(Landroidx/compose/runtime/GapComposer;)V
    .locals 10
    sget-object v0, Landroidx/compose/ui/platform/AndroidCompositionLocals_androidKt;->LocalContext:Landroidx/compose/runtime/StaticProvidableCompositionLocal;
    invoke-virtual {p0, v0}, Landroidx/compose/runtime/GapComposer;->consume(Landroidx/compose/runtime/ProvidableCompositionLocal;)Ljava/lang/Object;
    move-result-object v1
    check-cast v1, Landroid/content/Context;
    new-instance v0, Lpad7/LinkRow;
    invoke-direct {v0, v1}, Lpad7/LinkRow;-><init>(Landroid/content/Context;)V
    const/4 v1, 0x0
    const/4 v2, 0x0
    const/4 v3, 0x0
    const/4 v4, 0x0
    const/4 v5, 0x0
    new-instance v6, Lpad7/LinkLabel;
    invoke-direct {v6}, Lpad7/LinkLabel;-><init>()V
    move-object v7, p0
    const/4 v8, 0x0
    const/16 v9, 0x1fe
    invoke-static/range {v0 .. v9}, Landroidx/compose/material3/CardKt;->TextButton(Lkotlin/jvm/functions/Function0;Landroidx/compose/ui/Modifier;ZLandroidx/compose/ui/graphics/Shape;Landroidx/compose/material3/ButtonColors;Landroidx/compose/foundation/layout/PaddingValues;Lkotlin/jvm/functions/Function3;Landroidx/compose/runtime/GapComposer;II)V
    return-void
.end method
