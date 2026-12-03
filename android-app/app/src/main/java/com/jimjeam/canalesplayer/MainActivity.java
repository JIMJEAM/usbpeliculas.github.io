package com.jimjeam.canalesplayer;

import android.app.Activity;
import android.app.PictureInPictureParams;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Rational;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MainActivity extends Activity {
    private static final Pattern GROUP_PATTERN = Pattern.compile("group-title=\"([^\"]*)\"");
    private static final Pattern DESCRIPTION_PATTERN = Pattern.compile("description=\"([^\"]*)\"");
    private static final Pattern POSTER_PATTERN = Pattern.compile("tvg-logo=\"([^\"]*)\"");
    private static final Pattern TVG_NAME_PATTERN = Pattern.compile("tvg-name=\"([^\"]*)\"");
    private static final String[] MOVIES_URLS = {
            "https://raw.githubusercontent.com/TVPRO20/Newpelis22/master/pelis22.m3u",
            "https://raw.githubusercontent.com/Socket80/Peliculas/ae80e09613c02c66b2134b70d768e0f5dfa54aea/m3u",
            "https://raw.githubusercontent.com/santiagoalanezrocha55-ai/Lista-pelis-m3u/main/Peliculas",
            "https://pelisplaya.net/movies.m3u"
    };
    private static final long PLAYER_CONTROLS_HIDE_DELAY_MS = 5000;
    private static final int MAX_RECONNECT_ATTEMPTS = 3;

    private final ArrayList<Movie> allMovies = new ArrayList<>();
    private final ArrayList<Movie> displayedMovies = new ArrayList<>();
    private final ArrayList<String> categories = new ArrayList<>();
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService posterExecutor = Executors.newFixedThreadPool(3);
    private final Set<String> loadingPosters = Collections.synchronizedSet(new HashSet<>());
    private final LruCache<String, Bitmap> posterCache = new LruCache<String, Bitmap>(8 * 1024) {
        @Override
        protected int sizeOf(String key, Bitmap bitmap) {
            return Math.max(1, bitmap.getByteCount() / 1024);
        }
    };
    private final Handler controlsHandler = new Handler(Looper.getMainLooper());
    private final Runnable hidePlayerControlsRunnable = this::hidePlayerControls;
    private final Runnable hideGestureHudRunnable = this::hideGestureHud;

    private ExoPlayer player;
    private String selectedUrl;
    private String selectedMimeType;
    private String selectedMovieName = "";
    private String currentCategory = "Todos";
    private int reconnectAttempts = 0;

    private boolean isMoviesMode;
    private boolean isRefreshingMovies = false;

    private View rootLayout;
    private TextView appTitle;
    private FrameLayout playerContainer;
    private PlayerView playerView;
    private TextView statusText;
    private Button openExternalButton;
    private Button refreshMoviesButton;
    private ImageButton resizeModeButton;
    private ImageButton pipToggleButton;
    private ImageButton fullscreenToggleButton;
    private ImageButton playlistToggleButton;
    private ImageButton closePlaylistButton;
    private ImageButton muteButton;
    private ImageButton volumeDownButton;
    private ImageButton volumeUpButton;
    private EditText searchInput;
    private SeekBar volumeSeekBar;
    private View volumeControls;
    private View fullscreenMoviePanel;
    private GridView movieList;
    private ListView fullscreenMovieList;
    private LinearLayout categoryContainer;
    private HorizontalScrollView categoryScrollView;
    private LinearLayout gestureHud;
    private ImageView gestureHudIcon;
    private TextView gestureHudText;
    private LinearLayout bufferingOverlay;
    private TextView bufferingText;

    private ArrayAdapter<Movie> movieAdapter;
    private boolean isFillScreen;
    private boolean isFullscreen;
    private boolean isAutoFullscreen;
    private boolean hasPlaybackError;
    private boolean arePlayerControlsVisible = true;
    private int lastAudibleVolume = 100;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        setContentView(R.layout.activity_main);

        initViews();
        setupPlayer();
        setupVolumeControls();
        setupGestures();
        setupMovieAdapters();
        loadChannels();
        updateModeUi();
        showPlayerControls();
    }

    private void loadPoster(String posterUrl, ImageView posterView) {
        posterView.setTag(posterUrl);
        Bitmap cachedPoster = posterUrl == null || posterUrl.isEmpty()
                ? null : posterCache.get(posterUrl);
        if (cachedPoster != null) {
            posterView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            posterView.setImageBitmap(cachedPoster);
            return;
        }

        posterView.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        posterView.setImageResource(android.R.drawable.ic_menu_gallery);
        if (posterUrl == null || !(posterUrl.startsWith("http://")
                || posterUrl.startsWith("https://")) || !loadingPosters.add(posterUrl)) return;

        posterExecutor.execute(() -> {
            Bitmap bitmap = null;
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(posterUrl).openConnection();
                connection.setConnectTimeout(7000);
                connection.setReadTimeout(10000);
                connection.setInstanceFollowRedirects(true);
                try (InputStream input = connection.getInputStream()) {
                    bitmap = BitmapFactory.decodeStream(input);
                }
                if (bitmap != null) posterCache.put(posterUrl, bitmap);
            } catch (IOException error) {
                android.util.Log.w("MoviePlayer", "No se pudo cargar la portada.", error);
            } finally {
                if (connection != null) connection.disconnect();
                loadingPosters.remove(posterUrl);
            }

            if (bitmap != null) {
                Bitmap loadedBitmap = bitmap;
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()
                            && posterUrl.equals(posterView.getTag())) {
                            posterView.setScaleType(ImageView.ScaleType.CENTER_CROP);
                        posterView.setImageBitmap(loadedBitmap);
                    }
                });
            }
        });
    }

    private void initViews() {
        rootLayout = findViewById(R.id.rootLayout);
        appTitle = findViewById(R.id.appTitle);
        playerContainer = findViewById(R.id.playerContainer);
        playerView = findViewById(R.id.playerView);
        searchInput = findViewById(R.id.searchInput);
        movieList = findViewById(R.id.movieList);
        statusText = findViewById(R.id.statusText);
        openExternalButton = findViewById(R.id.openExternalButton);
        refreshMoviesButton = findViewById(R.id.refreshMoviesButton);
        resizeModeButton = findViewById(R.id.resizeModeButton);
        pipToggleButton = findViewById(R.id.pipToggleButton);
        fullscreenToggleButton = findViewById(R.id.fullscreenToggleButton);
        playlistToggleButton = findViewById(R.id.playlistToggleButton);
        closePlaylistButton = findViewById(R.id.closePlaylistButton);
        fullscreenMoviePanel = findViewById(R.id.fullscreenMoviePanel);
        fullscreenMovieList = findViewById(R.id.fullscreenMovieList);
        volumeControls = findViewById(R.id.volumeControls);
        volumeSeekBar = findViewById(R.id.volumeSeekBar);
        muteButton = findViewById(R.id.muteButton);
        volumeDownButton = findViewById(R.id.volumeDownButton);
        volumeUpButton = findViewById(R.id.volumeUpButton);
        categoryContainer = findViewById(R.id.categoryContainer);
        categoryScrollView = findViewById(R.id.categoryScrollView);
        gestureHud = findViewById(R.id.gestureHud);
        gestureHudIcon = findViewById(R.id.gestureHudIcon);
        gestureHudText = findViewById(R.id.gestureHudText);
        bufferingOverlay = findViewById(R.id.bufferingOverlay);
        bufferingText = findViewById(R.id.bufferingText);

        ViewCompat.setOnApplyWindowInsetsListener(rootLayout, (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            int padding = isFullscreen ? 0
                    : Math.round(12 * getResources().getDisplayMetrics().density);
            view.setPadding(systemBars.left + padding, systemBars.top + padding,
                    systemBars.right + padding, systemBars.bottom + padding);
            return insets;
        });

        playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
        updateResizeModeButton();
        resizeModeButton.setOnClickListener(view -> {
            isFillScreen = !isFillScreen;
            playerView.setResizeMode(isFillScreen
                    ? AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    : AspectRatioFrameLayout.RESIZE_MODE_FIT);
            updateResizeModeButton();
        });

        pipToggleButton.setOnClickListener(view -> enterPipMode());
        fullscreenToggleButton.setOnClickListener(view -> {
            if (isFullscreen && isAutoFullscreen) isAutoFullscreen = false;
            setFullscreen(!isFullscreen);
        });

        playlistToggleButton.setOnClickListener(view -> {
            if (fullscreenMoviePanel.getVisibility() == View.VISIBLE) {
                setPlaylistPanelVisible(false);
            } else {
                setPlaylistPanelVisible(true);
            }
        });
        closePlaylistButton.setOnClickListener(view -> setPlaylistPanelVisible(false));
        openExternalButton.setOnClickListener(view -> openSelectedMovieExternally());
        refreshMoviesButton.setOnClickListener(view -> toggleContentMode());

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                applyCurrentFilters();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void setupPlayer() {
        player = new ExoPlayer.Builder(this).build();
        player.setVolume(1f);
        playerView.setPlayer(player);
        player.addListener(new Player.Listener() {
            @Override
            public void onPlaybackStateChanged(int playbackState) {
                if (playbackState == Player.STATE_BUFFERING) {
                    bufferingOverlay.setVisibility(View.VISIBLE);
                    bufferingText.setText("Cargando transmisión...");
                } else if (playbackState == Player.STATE_READY) {
                    bufferingOverlay.setVisibility(View.GONE);
                    reconnectAttempts = 0;
                    hasPlaybackError = false;
                    statusText.setText("Reproduciendo: " + selectedMovieName);
                }
            }

            @Override
            public void onPlayerError(PlaybackException error) {
                if (reconnectAttempts < MAX_RECONNECT_ATTEMPTS && selectedUrl != null) {
                    reconnectAttempts++;
                    bufferingOverlay.setVisibility(View.VISIBLE);
                    bufferingText.setText("Reconectando (" + reconnectAttempts + "/" + MAX_RECONNECT_ATTEMPTS + ")...");
                    controlsHandler.postDelayed(() -> {
                        if (player != null && selectedUrl != null) {
                            player.prepare();
                            player.play();
                        }
                    }, 2000);
                } else {
                    bufferingOverlay.setVisibility(View.GONE);
                    hasPlaybackError = true;
                    statusText.setText("No se pudo reproducir este contenido. Prueba abrirlo en otro reproductor.");
                    if (!isFullscreen) openExternalButton.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    private void setupGestures() {
        playerView.setOnTouchListener(new View.OnTouchListener() {
            private float startX;
            private float startY;
            private int startVolume;
            private float startBrightness;
            private boolean isDragging;
            private static final int TOUCH_SLOP = 20;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = event.getX();
                        startY = event.getY();
                        startVolume = volumeSeekBar.getProgress();
                        WindowManager.LayoutParams lp = getWindow().getAttributes();
                        startBrightness = lp.screenBrightness < 0 ? 0.5f : lp.screenBrightness;
                        isDragging = false;
                        break;
                    case MotionEvent.ACTION_MOVE:
                        float deltaY = startY - event.getY();
                        if (!isDragging && (Math.abs(deltaY) > TOUCH_SLOP || Math.abs(event.getX() - startX) > TOUCH_SLOP)) {
                            isDragging = true;
                        }
                        if (isDragging) {
                            float height = v.getHeight() > 0 ? v.getHeight() : 500f;
                            float percentDelta = (deltaY / height);
                            if (startX < v.getWidth() / 2f) {
                                // Gesture left: Brightness
                                float newBrightness = Math.max(0.05f, Math.min(1.0f, startBrightness + percentDelta));
                                WindowManager.LayoutParams layoutParams = getWindow().getAttributes();
                                layoutParams.screenBrightness = newBrightness;
                                getWindow().setAttributes(layoutParams);
                                showGestureHud(R.drawable.ic_brightness, "Brillo: " + Math.round(newBrightness * 100) + "%");
                            } else {
                                // Gesture right: Volume
                                int newVol = Math.max(0, Math.min(100, Math.round(startVolume + percentDelta * 100)));
                                volumeSeekBar.setProgress(newVol);
                                setPlayerVolume(newVol);
                                showGestureHud(newVol == 0 ? R.drawable.ic_volume_mute : R.drawable.ic_volume_up,
                                        "Volumen: " + newVol + "%");
                            }
                            return true;
                        }
                        break;
                    case MotionEvent.ACTION_UP:
                        if (!isDragging) {
                            togglePlayerControls();
                        }
                        break;
                }
                return true;
            }
        });
    }

    private void showGestureHud(int iconRes, String text) {
        controlsHandler.removeCallbacks(hideGestureHudRunnable);
        gestureHudIcon.setImageResource(iconRes);
        gestureHudText.setText(text);
        gestureHud.setVisibility(View.VISIBLE);
        controlsHandler.postDelayed(hideGestureHudRunnable, 1200);
    }

    private void hideGestureHud() {
        if (gestureHud != null) {
            gestureHud.setVisibility(View.GONE);
        }
    }

    private void enterPipMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                PictureInPictureParams.Builder pipBuilder = new PictureInPictureParams.Builder();
                pipBuilder.setAspectRatio(new Rational(16, 9));
                enterPictureInPictureMode(pipBuilder.build());
            } catch (Exception e) {
                android.util.Log.w("MoviePlayer", "Error al activar Picture-in-Picture", e);
            }
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode, Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);
        if (isInPictureInPictureMode) {
            hidePlayerControls();
            setPlaylistPanelVisible(false);
            rootLayout.setPadding(0, 0, 0, 0);
            appTitle.setVisibility(View.GONE);
            searchInput.setVisibility(View.GONE);
            volumeControls.setVisibility(View.GONE);
            categoryScrollView.setVisibility(View.GONE);
            statusText.setVisibility(View.GONE);
            refreshMoviesButton.setVisibility(View.GONE);
            openExternalButton.setVisibility(View.GONE);
            movieList.setVisibility(View.GONE);
            ViewGroup.LayoutParams params = playerContainer.getLayoutParams();
            params.height = ViewGroup.LayoutParams.MATCH_PARENT;
            playerContainer.setLayoutParams(params);
        } else {
            setFullscreen(isFullscreen);
        }
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (player != null && player.isPlaying() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            enterPipMode();
        }
    }

    private void setupVolumeControls() {
        volumeSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) setPlayerVolume(progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        volumeDownButton.setOnClickListener(view -> adjustPlayerVolume(-10));
        volumeUpButton.setOnClickListener(view -> adjustPlayerVolume(10));
        muteButton.setOnClickListener(view -> toggleMute());
        updateMuteButton();
    }

    private void adjustPlayerVolume(int change) {
        int volume = Math.max(0, Math.min(100, volumeSeekBar.getProgress() + change));
        volumeSeekBar.setProgress(volume);
        setPlayerVolume(volume);
    }

    private void toggleMute() {
        int volume = volumeSeekBar.getProgress();
        if (volume > 0) {
            lastAudibleVolume = volume;
            volume = 0;
        } else {
            volume = lastAudibleVolume > 0 ? lastAudibleVolume : 50;
        }
        volumeSeekBar.setProgress(volume);
        setPlayerVolume(volume);
    }

    private void setPlayerVolume(int volume) {
        if (player != null) player.setVolume(volume / 100f);
        if (volume > 0) lastAudibleVolume = volume;
        updateMuteButton();
    }

    private void updateMuteButton() {
        boolean muted = volumeSeekBar.getProgress() == 0;
        muteButton.setImageResource(muted
                ? R.drawable.ic_volume_mute : R.drawable.ic_volume_up);
        muteButton.setContentDescription(muted ? "Activar sonido" : "Silenciar");
    }

    private void updateResizeModeButton() {
        String description = isFillScreen ? "Llenar pantalla" : "Ajustar pantalla";
        resizeModeButton.setImageResource(isFillScreen
                ? R.drawable.ic_zoom_screen : R.drawable.ic_fit_screen);
        resizeModeButton.setContentDescription(
                "Modo de imagen: " + description + ". Pulsa para cambiar el ajuste.");
    }

    private void setFullscreen(boolean fullscreen) {
        isFullscreen = fullscreen;
        rootLayout.setBackgroundResource(fullscreen
                ? android.R.color.black : R.drawable.app_background);
        getWindow().setStatusBarColor(fullscreen ? Color.BLACK : Color.TRANSPARENT);
        getWindow().setNavigationBarColor(fullscreen ? Color.BLACK : Color.TRANSPARENT);
        if (!fullscreen) setPlaylistPanelVisible(false);

        int visibility = fullscreen ? View.GONE : View.VISIBLE;
        appTitle.setVisibility(visibility);
        searchInput.setVisibility(visibility);
        volumeControls.setVisibility(visibility);
        categoryScrollView.setVisibility(visibility);
        statusText.setVisibility(visibility);
        refreshMoviesButton.setVisibility(visibility);
        movieList.setVisibility(visibility);
        openExternalButton.setVisibility(!fullscreen && hasPlaybackError ? View.VISIBLE : View.GONE);

        ViewGroup.LayoutParams playerParams = playerContainer.getLayoutParams();
        playerParams.height = fullscreen
                ? ViewGroup.LayoutParams.MATCH_PARENT
                : Math.round(220 * getResources().getDisplayMetrics().density);
        playerContainer.setLayoutParams(playerParams);

        fullscreenToggleButton.setImageResource(fullscreen
                ? R.drawable.ic_fullscreen_exit : R.drawable.ic_fullscreen);
        fullscreenToggleButton.setContentDescription(fullscreen
                ? "Salir de pantalla completa" : "Activar pantalla completa");

        WindowInsetsControllerCompat insetsController =
                WindowCompat.getInsetsController(getWindow(), rootLayout);
        if (fullscreen) {
            insetsController.setSystemBarsBehavior(
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            insetsController.hide(WindowInsetsCompat.Type.systemBars());
        } else {
            insetsController.show(WindowInsetsCompat.Type.systemBars());
        }
        ViewCompat.requestApplyInsets(rootLayout);
        showPlayerControls();
    }

    private void setPlaylistPanelVisible(boolean visible) {
        fullscreenMoviePanel.setVisibility(visible ? View.VISIBLE : View.GONE);
        playlistToggleButton.setContentDescription(visible
                ? "Ocultar lista de reproducción" : "Mostrar lista de reproducción sobre el video");
        showPlayerControls();
    }

    private void togglePlayerControls() {
        if (arePlayerControlsVisible) {
            hidePlayerControls();
        } else {
            showPlayerControls();
        }
    }

    private void showPlayerControls() {
        controlsHandler.removeCallbacks(hidePlayerControlsRunnable);
        arePlayerControlsVisible = true;
        resizeModeButton.setVisibility(View.VISIBLE);
        pipToggleButton.setVisibility(View.VISIBLE);
        fullscreenToggleButton.setVisibility(View.VISIBLE);
        playlistToggleButton.setVisibility(View.VISIBLE);
        closePlaylistButton.setVisibility(fullscreenMoviePanel.getVisibility() == View.VISIBLE
                ? View.VISIBLE : View.INVISIBLE);
        controlsHandler.postDelayed(hidePlayerControlsRunnable, PLAYER_CONTROLS_HIDE_DELAY_MS);
    }

    private void hidePlayerControls() {
        arePlayerControlsVisible = false;
        View focusedView = getCurrentFocus();
        if (focusedView == resizeModeButton || focusedView == pipToggleButton
                || focusedView == fullscreenToggleButton || focusedView == playlistToggleButton
                || focusedView == closePlaylistButton) {
            focusedView.clearFocus();
        }
        resizeModeButton.setVisibility(View.INVISIBLE);
        pipToggleButton.setVisibility(View.INVISIBLE);
        fullscreenToggleButton.setVisibility(View.INVISIBLE);
        playlistToggleButton.setVisibility(View.INVISIBLE);
        closePlaylistButton.setVisibility(View.INVISIBLE);
    }

    private void setupMovieAdapters() {
        movieAdapter = createMovieAdapter();
        movieList.setAdapter(movieAdapter);
        fullscreenMovieList.setAdapter(movieAdapter);
        movieList.setOnItemClickListener((parent, view, position, id) ->
                playSelectedMovie(parent, position));
        fullscreenMovieList.setOnItemClickListener((parent, view, position, id) ->
                playSelectedMovie(parent, position));
    }

    private void playSelectedMovie(AdapterView<?> parent, int position) {
        Movie movie = (Movie) parent.getItemAtPosition(position);
        if (movie != null) {
            playMovie(movie);
            setPlaylistPanelVisible(false);
        }
    }

    private ArrayAdapter<Movie> createMovieAdapter() {
        return new ArrayAdapter<Movie>(
                this,
                R.layout.movie_list_item,
                R.id.movieTitle,
                displayedMovies
        ) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View row = convertView == null
                        ? MainActivity.this.getLayoutInflater().inflate(R.layout.movie_list_item, parent, false)
                        : convertView;
                Movie movie = getItem(position);
                if (movie != null) {
                    TextView title = row.findViewById(R.id.movieTitle);
                    TextView genre = row.findViewById(R.id.movieGenre);
                    ImageView poster = row.findViewById(R.id.moviePoster);
                    title.setText(movie.name);
                    genre.setText(movie.genre);
                    genre.setVisibility(movie.genre == null || movie.genre.trim().isEmpty()
                            ? View.GONE : View.VISIBLE);
                    row.setMinimumHeight(Math.round((isMoviesMode ? 180 : 60)
                            * getResources().getDisplayMetrics().density));
                    poster.setVisibility(isMoviesMode ? View.VISIBLE : View.GONE);
                    if (isMoviesMode) loadPoster(movie.posterUrl, poster);
                }
                return row;
            }

        };
    }

    private void applyCurrentFilters() {
        if (movieAdapter == null) return;

        String query = searchInput.getText().toString().trim().toLowerCase(Locale.ROOT);
        displayedMovies.clear();
        for (Movie movie : allMovies) {
            boolean matchesCategory = currentCategory.equals("Todos")
                    || (movie.genre != null && movie.genre.equalsIgnoreCase(currentCategory));
            boolean matchesQuery = query.isEmpty()
                    || movie.name.toLowerCase(Locale.ROOT).contains(query)
                    || (movie.genre != null && movie.genre.toLowerCase(Locale.ROOT).contains(query))
                    || (movie.description != null
                    && movie.description.toLowerCase(Locale.ROOT).contains(query));
            if (matchesCategory && matchesQuery) displayedMovies.add(movie);
        }
        movieAdapter.notifyDataSetChanged();
    }

    private void updateCategoriesBar() {
        LinkedHashSet<String> distinctGroups = new LinkedHashSet<>();
        distinctGroups.add("Todos");
        for (Movie movie : allMovies) {
            if (movie.genre != null && !movie.genre.trim().isEmpty() && !movie.genre.trim().equals("-")) {
                distinctGroups.add(movie.genre.trim());
            }
        }
        categories.clear();
        categories.addAll(distinctGroups);

        categoryContainer.removeAllViews();
        float density = getResources().getDisplayMetrics().density;
        int padH = Math.round(14 * density);
        int padV = Math.round(6 * density);
        int marginH = Math.round(4 * density);

        for (String cat : categories) {
            Button pill = new Button(this);
            pill.setText(cat);
            pill.setTextSize(12);
            pill.setAllCaps(false);
            pill.setPadding(padH, padV, padH, padV);
            pill.setFocusable(true);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, Math.round(36 * density));
            lp.setMargins(marginH, 0, marginH, 0);
            pill.setLayoutParams(lp);

            boolean isSelected = cat.equalsIgnoreCase(currentCategory);
            pill.setBackgroundResource(isSelected ? R.drawable.category_tab_selected : R.drawable.category_tab_unselected);
            pill.setTextColor(isSelected ? Color.WHITE : Color.parseColor("#CBD5E1"));

            pill.setOnClickListener(v -> {
                currentCategory = cat;
                updateCategoriesBar();
                applyCurrentFilters();
            });
            categoryContainer.addView(pill);
        }
    }

    private void loadChannels() {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                getAssets().open("channels.m3u"), StandardCharsets.UTF_8))) {
            ArrayList<Movie> channels = parseMovies(reader);
            replaceMovies(channels);
            statusText.setText(channels.size() + " canales disponibles");
        } catch (IOException error) {
            android.util.Log.e("MoviePlayer", "No se pudo cargar la lista de canales incluida.", error);
            allMovies.clear();
            displayedMovies.clear();
            updateCategoriesBar();
            applyCurrentFilters();
            statusText.setText("No se pudo cargar la lista local de canales.");
        }
    }

    private void toggleContentMode() {
        isMoviesMode = !isMoviesMode;
        currentCategory = "Todos";
        searchInput.setText("");
        updateModeUi();

        if (isMoviesMode) {
            allMovies.clear();
            displayedMovies.clear();
            updateCategoriesBar();
            movieAdapter.notifyDataSetChanged();
            statusText.setText("Cargando catálogo de películas...");
            refreshMovies();
        } else {
            loadChannels();
        }
    }

    private void updateModeUi() {
        refreshMoviesButton.setText(isMoviesMode ? "Ver canales" : "Ver películas");
        appTitle.setText(isMoviesMode ? "CanalesPlayer · Películas" : "CanalesPlayer · Canales");
        searchInput.setHint(isMoviesMode ? "Buscar películas..." : "Buscar canales...");
        movieList.setNumColumns(isMoviesMode ? GridView.AUTO_FIT : 1);
    }

    private void refreshMovies() {
        if (isRefreshingMovies || !isMoviesMode) return;

        isRefreshingMovies = true;

        ioExecutor.execute(() -> {
            try {
                ArrayList<Movie> updatedMovies = downloadMovies();
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (!isMoviesMode) {
                        finishMovieRefresh();
                        return;
                    }
                    replaceMovies(updatedMovies);
                    statusText.setText(updatedMovies.size() + " películas disponibles");
                    finishMovieRefresh();
                });
            } catch (IOException error) {
                android.util.Log.w("MoviePlayer", "No se pudo actualizar la lista M3U.", error);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (isMoviesMode) statusText.setText("No se pudo cargar películas. Los canales siguen disponibles.");
                    finishMovieRefresh();
                });
            }
        });
    }

    private void finishMovieRefresh() {
        isRefreshingMovies = false;
    }

    private ArrayList<Movie> downloadMovies() throws IOException {
        IOException lastError = null;
        for (String moviesUrl : MOVIES_URLS) {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(moviesUrl).openConnection();
                connection.setConnectTimeout(7000);
                connection.setReadTimeout(10000);
                connection.setInstanceFollowRedirects(true);
                connection.setRequestProperty("Accept",
                        "audio/x-mpegurl, application/vnd.apple.mpegurl, text/plain");

                int responseCode = connection.getResponseCode();
                if (responseCode < 200 || responseCode >= 300) {
                    throw new IOException("El servidor respondió con HTTP " + responseCode + ".");
                }
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                        connection.getInputStream(), StandardCharsets.UTF_8))) {
                    return parseMovies(reader);
                }
            } catch (IOException error) {
                lastError = error;
                android.util.Log.w("MoviePlayer", "No se pudo cargar la lista M3U: " + moviesUrl, error);
            } finally {
                if (connection != null) connection.disconnect();
            }
        }
        throw lastError == null ? new IOException("No hay listas M3U disponibles.") : lastError;
    }

    private ArrayList<Movie> parseMovies(BufferedReader reader) throws IOException {
        ArrayList<Movie> parsedMovies = new ArrayList<>();
        String currentInfo = null;
        String line;

        while ((line = reader.readLine()) != null) {
            line = line.trim();
            if (line.startsWith("#EXTINF:")) {
                currentInfo = line;
            } else if (!line.isEmpty() && !line.startsWith("#") && currentInfo != null
                    && (line.startsWith("http://") || line.startsWith("https://"))) {
                parsedMovies.add(new Movie(parseName(currentInfo), parseDescription(currentInfo),
                        line, parseGroup(currentInfo), parsePoster(currentInfo)));
                currentInfo = null;
            }
        }
        if (parsedMovies.isEmpty()) {
            throw new IOException("La lista recibida no contiene películas válidas.");
        }
        return parsedMovies;
    }

    private void replaceMovies(ArrayList<Movie> updatedMovies) {
        allMovies.clear();
        allMovies.addAll(updatedMovies);
        updateCategoriesBar();
        applyCurrentFilters();
    }

    private String parseName(String extinf) {
        Matcher tvgNameMatcher = TVG_NAME_PATTERN.matcher(extinf);
        if (tvgNameMatcher.find() && !tvgNameMatcher.group(1).trim().isEmpty()) {
            return tvgNameMatcher.group(1).trim();
        }
        int comma = extinf.lastIndexOf(',');
        if (comma >= 0 && comma < extinf.length() - 1) {
            return extinf.substring(comma + 1).trim();
        }
        return "Película sin nombre";
    }

    private String parseDescription(String extinf) {
        Matcher matcher = DESCRIPTION_PATTERN.matcher(extinf);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        return "";
    }

    private String parseGroup(String extinf) {
        Matcher matcher = GROUP_PATTERN.matcher(extinf);
        return matcher.find() ? matcher.group(1).trim() : "";
    }

    private String parsePoster(String extinf) {
        Matcher matcher = POSTER_PATTERN.matcher(extinf);
        return matcher.find() ? matcher.group(1).trim() : "";
    }

    private void playMovie(Movie movie) {
        selectedUrl = movie.videoUrl;
        selectedMovieName = movie.name;
        selectedMimeType = inferMimeType(movie.videoUrl);
        reconnectAttempts = 0;
        hasPlaybackError = false;
        openExternalButton.setVisibility(View.GONE);
        statusText.setText("Cargando: " + movie.name);

        MediaItem.Builder mediaItem = new MediaItem.Builder().setUri(movie.videoUrl);
        if (selectedMimeType != null) mediaItem.setMimeType(selectedMimeType);

        player.setMediaItem(mediaItem.build());
        player.prepare();
        player.play();
        if (getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE
                && !isFullscreen) {
            isAutoFullscreen = true;
            setFullscreen(true);
        }
    }

    private String inferMimeType(String url) {
        String path = Uri.parse(url).getLastPathSegment();
        String lowerPath = path == null ? "" : path.toLowerCase(Locale.ROOT);

        if (lowerPath.endsWith(".mpd")) return MimeTypes.APPLICATION_MPD;
        if (lowerPath.endsWith(".m3u8") || !lowerPath.contains(".")) return MimeTypes.APPLICATION_M3U8;
        if (lowerPath.endsWith(".flv")) return "video/x-flv";
        return null;
    }

    private void openSelectedMovieExternally() {
        if (selectedUrl == null) return;

        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(Uri.parse(selectedUrl),
                selectedMimeType == null ? "video/*" : selectedMimeType);
        try {
            startActivity(Intent.createChooser(intent, "Abrir película con"));
        } catch (ActivityNotFoundException error) {
            statusText.setText("No hay otra app instalada que pueda abrir esta película.");
        }
    }

    @Override
    public void onUserInteraction() {
        super.onUserInteraction();
        showPlayerControls();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN && isNavigationKey(event.getKeyCode())) {
            boolean controlsWereHidden = !arePlayerControlsVisible;
            boolean movieListHasFocus = movieList.hasFocus() || fullscreenMovieList.hasFocus();
            showPlayerControls();

            if (controlsWereHidden && !movieListHasFocus) {
                playlistToggleButton.requestFocus();
                if (event.getKeyCode() == KeyEvent.KEYCODE_DPAD_CENTER
                        || event.getKeyCode() == KeyEvent.KEYCODE_ENTER) {
                    return true;
                }
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private boolean isNavigationKey(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_DPAD_UP
                || keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                || keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
                || keyCode == KeyEvent.KEYCODE_DPAD_CENTER
                || keyCode == KeyEvent.KEYCODE_ENTER;
    }

    @Override
    protected void onStart() {
        super.onStart();
        showPlayerControls();
    }

    @Override
    protected void onStop() {
        super.onStop();
        controlsHandler.removeCallbacks(hidePlayerControlsRunnable);
        controlsHandler.removeCallbacks(hideGestureHudRunnable);
        if (player != null && !isInPictureInPictureModeCompat()) {
            player.pause();
        }
    }

    private boolean isInPictureInPictureModeCompat() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isInPictureInPictureMode();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
                && selectedUrl != null && !isFullscreen) {
            isAutoFullscreen = true;
            setFullscreen(true);
        } else if (newConfig.orientation == Configuration.ORIENTATION_PORTRAIT
                && isAutoFullscreen) {
            isAutoFullscreen = false;
            setFullscreen(false);
        }
    }

    @Override
    public void onBackPressed() {
        if (fullscreenMoviePanel.getVisibility() == View.VISIBLE) {
            setPlaylistPanelVisible(false);
            return;
        }
        if (isFullscreen) {
            if (isAutoFullscreen) isAutoFullscreen = false;
            setFullscreen(false);
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        ioExecutor.shutdownNow();
        posterExecutor.shutdownNow();
        controlsHandler.removeCallbacks(hidePlayerControlsRunnable);
        controlsHandler.removeCallbacks(hideGestureHudRunnable);
        if (player != null) {
            player.release();
            player = null;
        }
    }
}