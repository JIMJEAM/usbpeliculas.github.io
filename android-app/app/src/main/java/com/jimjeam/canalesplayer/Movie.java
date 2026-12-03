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
    final String posterUrl;

    Movie(String name, String description, String videoUrl, String genre, String posterUrl) {
        this.name = name;
        this.description = description;
        this.videoUrl = videoUrl;
        this.genre = genre;
        this.posterUrl = posterUrl;
    }

    @Override
    public String toString() {
        return name;
    }
}