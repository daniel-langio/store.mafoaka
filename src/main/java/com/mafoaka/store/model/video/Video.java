package com.mafoaka.store.model.video;

/** What a page plays: src is the file URL, the link, or the YouTube embed URL according to the kind. */
public record Video(VideoKind kind, String src) { }
