package com.mafoaka.store.endpoint.web;

/** An active filter of the home page: its label and the queries without it and with it inverted. */
public record FilterChip(String label, boolean exclude, String removeQuery, String invertQuery) { }
