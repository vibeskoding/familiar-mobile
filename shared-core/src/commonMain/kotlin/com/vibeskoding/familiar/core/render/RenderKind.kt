package com.vibeskoding.familiar.core.render

/** What draws a fence, a file or a tool output. [key] is the name the corpus and the sibling app use. */
public enum class RenderKind(public val key: String) {
    Ansi("ansi"),
    Csv("csv"),
    Diff("diff"),
    Drawio("drawio"),
    Excalidraw("excalidraw"),
    Graphviz("graphviz"),
    Image("image"),
    Json("json"),
    Math("math"),
    Mermaid("mermaid"),
    Notebook("notebook"),

    /** The escaped text: what is shown when nothing else claims the content. */
    Source("source"),
    Svg("svg"),
    Tsv("tsv"),
}
