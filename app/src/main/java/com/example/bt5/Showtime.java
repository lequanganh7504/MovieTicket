package com.example.bt5;

public class Showtime {
    private String id;
    private String movieId;
    private String theaterId;
    private String theaterName;
    private String dateTime;

    public Showtime() {}

    public Showtime(String id, String movieId, String theaterId, String theaterName, String dateTime) {
        this.id = id;
        this.movieId = movieId;
        this.theaterId = theaterId;
        this.theaterName = theaterName;
        this.dateTime = dateTime;
    }

    public String getId() { return id; }
    public String getMovieId() { return movieId; }
    public String getTheaterId() { return theaterId; }
    public String getTheaterName() { return theaterName; }
    public String getDateTime() { return dateTime; }
}
