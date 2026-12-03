package com.jimjeam.canalesplayer;

/**
 * Represents a movie for streaming playback on Smart TV.
 * Designed for D-pad navigation focus handling.
 */
final class Movie {
    final String name;
    final String description;
    final String videoUrl;
    final String genre;

    Movie(String name, String description, String videoUrl, String genre) {
        this.name = name;
        this.description = description;
        this.videoUrl = videoUrl;
        this.genre = genre;
    }

    @Override
    public String toString() {
        return name;
    }
}