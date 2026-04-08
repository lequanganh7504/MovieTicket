package com.example.bt5;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.NotificationCompat;

import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MovieDetailsActivity extends AppCompatActivity {

    private ImageView ivMoviePoster;
    private TextView tvMovieTitle, tvMovieGenre, tvMovieDescription, tvSelectedSeats;
    private Spinner spTheaters, spShowtimes;
    private Button btnBookTicket, btnChooseSeats;
    private Toolbar toolbar;
    private DatabaseReference mDatabase;
    private FirebaseFirestore mFirestore;
    private FirebaseAuth mAuth;
    private String movieId;
    private Movie currentMovie;
    
    private List<Showtime> allShowtimesForMovie = new ArrayList<>();
    private List<String> theaterNames = new ArrayList<>();
    private Map<String, List<Showtime>> theaterToShowtimesMap = new HashMap<>();
    
    private Showtime selectedShowtime;
    private List<String> selectedSeatsList = new ArrayList<>();
    private final String[] allSeats = {"A1", "A2", "A3", "B1", "B2", "B3", "C1", "C2", "C3"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_movie_details);

        mAuth = FirebaseAuth.getInstance();
        mDatabase = FirebaseDatabase.getInstance().getReference();
        mFirestore = FirebaseFirestore.getInstance();
        movieId = getIntent().getStringExtra("movieId");

        initViews();
        setupToolbar();

        if (movieId != null) {
            loadMovieDetails();
            loadTheatersAndShowtimes();
        }

        btnChooseSeats.setOnClickListener(v -> showSeatSelectionDialog());
        btnBookTicket.setOnClickListener(v -> bookTicketToFirestore());
    }

    private void initViews() {
        ivMoviePoster = findViewById(R.id.ivMoviePosterDetail);
        tvMovieTitle = findViewById(R.id.tvMovieTitleDetail);
        tvMovieGenre = findViewById(R.id.tvMovieGenreDetail);
        tvMovieDescription = findViewById(R.id.tvMovieDescriptionDetail);
        tvSelectedSeats = findViewById(R.id.tvSelectedSeats);
        spTheaters = findViewById(R.id.spTheaters);
        spShowtimes = findViewById(R.id.spShowtimes);
        btnBookTicket = findViewById(R.id.btnBookTicket);
        btnChooseSeats = findViewById(R.id.btnChooseSeats);
    }

    private void setupToolbar() {
        toolbar = findViewById(R.id.toolbarDetails);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void showSeatSelectionDialog() {
        boolean[] checkedSeats = new boolean[allSeats.length];
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Choose your seats");
        builder.setMultiChoiceItems(allSeats, checkedSeats, (dialog, which, isChecked) -> {
            if (isChecked) selectedSeatsList.add(allSeats[which]);
            else selectedSeatsList.remove(allSeats[which]);
        });
        builder.setPositiveButton("OK", (dialog, which) -> {
            tvSelectedSeats.setText("Selected: " + selectedSeatsList.toString());
        });
        builder.show();
    }

    private void loadMovieDetails() {
        mDatabase.child("movies").child(movieId).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                currentMovie = snapshot.getValue(Movie.class);
                if (currentMovie != null) {
                    tvMovieTitle.setText(currentMovie.getTitle());
                    tvMovieGenre.setText(currentMovie.getGenre());
                    tvMovieDescription.setText(currentMovie.getDescription());
                    Glide.with(MovieDetailsActivity.this).load(currentMovie.getImageUrl()).into(ivMoviePoster);
                }
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void loadTheatersAndShowtimes() {
        mDatabase.child("showtimes").orderByChild("movieId").equalTo(movieId)
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        allShowtimesForMovie.clear();
                        theaterNames.clear();
                        theaterToShowtimesMap.clear();

                        for (DataSnapshot postSnapshot : snapshot.getChildren()) {
                            Showtime st = postSnapshot.getValue(Showtime.class);
                            if (st != null) {
                                allShowtimesForMovie.add(st);
                                String tName = st.getTheaterName();
                                if (!theaterNames.contains(tName)) {
                                    theaterNames.add(tName);
                                    theaterToShowtimesMap.put(tName, new ArrayList<>());
                                }
                                theaterToShowtimesMap.get(tName).add(st);
                            }
                        }

                        setupTheaterSpinner();
                    }
                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {}
                });
    }

    private void setupTheaterSpinner() {
        if (theaterNames.isEmpty()) return;
        ArrayAdapter<String> theaterAdapter = new ArrayAdapter<>(this, 
                R.layout.spinner_item, theaterNames);
        theaterAdapter.setDropDownViewResource(R.layout.spinner_dropdown_item);
        spTheaters.setAdapter(theaterAdapter);

        spTheaters.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String selectedTheater = theaterNames.get(position);
                updateShowtimeSpinner(selectedTheater);
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void updateShowtimeSpinner(String theaterName) {
        List<Showtime> showtimes = theaterToShowtimesMap.get(theaterName);
        List<String> showtimeStrings = new ArrayList<>();
        if (showtimes != null) {
            for (Showtime st : showtimes) {
                showtimeStrings.add(st.getDateTime());
            }
        }

        ArrayAdapter<String> showtimeAdapter = new ArrayAdapter<>(this, 
                R.layout.spinner_item, showtimeStrings);
        showtimeAdapter.setDropDownViewResource(R.layout.spinner_dropdown_item);
        spShowtimes.setAdapter(showtimeAdapter);

        spShowtimes.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (showtimes != null && !showtimes.isEmpty()) {
                    selectedShowtime = showtimes.get(position);
                }
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void bookTicketToFirestore() {
        if (mAuth.getCurrentUser() == null || selectedShowtime == null || selectedSeatsList.isEmpty()) {
            Toast.makeText(this, "Vui lòng chọn rạp, suất chiếu và chỗ ngồi", Toast.LENGTH_SHORT).show();
            return;
        }

        String userId = mAuth.getCurrentUser().getUid();
        Ticket ticket = new Ticket(
                "",
                userId,
                currentMovie.getId(),
                currentMovie.getTitle(),
                selectedShowtime.getDateTime(),
                selectedSeatsList.toString(),
                selectedShowtime.getTheaterName()
        );

        mFirestore.collection("tickets").add(ticket)
                .addOnSuccessListener(documentReference -> {
                    showBookingNotification(currentMovie.getTitle(), selectedShowtime.getDateTime());
                    scheduleNotification(currentMovie.getTitle(), selectedShowtime.getDateTime());
                    finish();
                })
                .addOnFailureListener(e -> Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void showBookingNotification(String movieTitle, String showtime) {
        NotificationManager notificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        String channelId = "booking_success_channel";

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(channelId, "Booking Success", NotificationManager.IMPORTANCE_HIGH);
            notificationManager.createNotificationChannel(channel);
        }

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, channelId)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Đặt vé thành công")
                .setContentText("Bạn đã đặt vé phim " + movieTitle + " vào lúc " + showtime)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true);

        notificationManager.notify((int) System.currentTimeMillis(), builder.build());
    }

    private void scheduleNotification(String movieTitle, String showtime) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());
        try {
            Date date = sdf.parse(showtime);
            if (date != null) {
                Calendar calendar = Calendar.getInstance();
                calendar.setTime(date);
                calendar.add(Calendar.MINUTE, -15);

                if (calendar.getTimeInMillis() < System.currentTimeMillis()) {
                    calendar.setTimeInMillis(System.currentTimeMillis() + 5000); 
                }

                Intent intent = new Intent(this, MovieReminderReceiver.class);
                intent.putExtra("movieTitle", movieTitle);
                intent.putExtra("showtime", showtime);

                PendingIntent pendingIntent = PendingIntent.getBroadcast(this, (int) System.currentTimeMillis(), intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                AlarmManager alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);

                if (alarmManager != null) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendar.getTimeInMillis(), pendingIntent);
                }
            }
        } catch (ParseException e) {
            e.printStackTrace();
        }
    }
}
