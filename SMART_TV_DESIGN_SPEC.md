# Smart TV Streaming App UI Specification
## D-pad Navigation Movie App (Modeled after Downloader-by-AFTVNews)

---

## Aesthetic Direction

**Design Philosophy:** Dark Cinema Theme for Smart TV Experience

This specification takes a **cinematic dark theme** approach optimized for large-screen TV displays with D-pad navigation. The design emphasizes:

- **Dark Mode Dominance:** Deep blacks (#0D0D0D to #1A1A1A) as primary backgrounds for immersive media viewing
- **Cinematic Typography:** Avenir Next for body text, Oswald for headers - both optimized for 4K+ display clarity
- **Accent Focus:** Deep red (#E50914) for primary actions, electric blue (#14F1E5) for secondary actions
- **Focus State Design:** Bold 3px glow effects that are clearly visible on large TV screens from viewing distance

**Why this works for Smart TV:**
- High contrast ensures readability from couch distance
- Generous spacing prevents accidental selections with imprecise D-pad clicks
- Animated focus transitions provide clear feedback without being distracting
- Content-focused layout minimizes UI chrome during playback

---

## Framework Detected

**Android (Java/Kotlin) with Media3 ExoPlayer**
- D-pad navigation via `dispatchKeyEvent()` with KEYCODE_DPAD_* constants
- Media3 PlayerView for video playback
- ListView with custom adapters for movie/carousel content
- HorizontalScrollView for category navigation

---

## Wireframes

### Screen 1: Main Home Screen (1920x1080)

```
+------------------------------------------------------------+
| STATUS BAR (24px)                                          |
|                                                            |
| APP LOGO                    [INICIO] [PELICULAS] [SERIES]  |
|                             [IP TV]    [CONTACTO]         |
|                                                            |
|  +------------------------------------------------------+  |
|  |              FEATURED MOVIE CAROUSEL                |  |
|  |                                                      |  |
|  |  [MOVIE POSTER]      [MOVIE POSTER]      [MOVIE POSTER]|  |  -- 3:4 aspect ratio
|  |  Los Juegos del Hambre:    Sinopsis...  Title         |
|  |  Amanecer en la Cosecha    corta      [boton Play]    |
|  |                                                      |
|  |  [ PREV ]                           [ NEXT ]         |
|  +------------------------------------------------------+  |
|                                                            |
|  RECOMMENDED FOR YOU                         >              |
|  +-----------------------------------------------+        |
|  | [P1] [P2] [P3] [P4] [P5] [P6] [P7] [P8] [P9] [..] |        |
|  |  Title                                               |
|  |  Year • Duration • Genre                            |
|  +-----------------------------------------------+        |
|                                                            |
|  NEW RELEASES                              >             |
|  +-----------------------------------------------+        |
|  | [P1] [P2] [P3] [P4] [P5] [P6] [P7] [P8] [P9] [..] |        |
|  +-----------------------------------------------+        |
|                                                            |
|  POPULAR NOW                                    >        |
|  +-----------------------------------------------+        |
|  | [P1] [P2] [P3] [P4] [P5] [P6] [P7] [P8] [P9] [..] |        |
|  +-----------------------------------------------+        |
|                                                            |
|  [ FOOTER NAVIGATION ]                                   |
|  [HOME] [SEARCH] [EXIT]                                    |
+------------------------------------------------------------+

Focus States (D-pad):
- Selected item: 3px solid #E50914 glow + subtle scale(1.05)
- Category tabs: Bottom border #E50914, text color #FFFFFF
- Carousel arrows: Visible on hover/focus, opacity 1
- Play button: Pulse animation on focus
```

### Screen 2: Movie Detail / Player Screen (Landscape)

```
+------------------------------------------------------------+
|                                                            |
|                    VIDEO PLAYER (16:9)                     |
|                    [ Full Screen ]                         |
|                                                            |
|  +------------------------------------------------------+  |
|  |                   MOVIE POSTER                       |  |
|  |  ┌────────────────────────────────────────────┐      |  |
|  |  │ Los Juegos del Hambre:                   │      |  |
|  |  │ Amanecer en la Cosecha                   │      |  |
|  |  │                                            │      |  |
|  |  │ [PLAY]   [ADD TO FAVORITES]   [INFO]     │      |  |
|  |  │                                            │      |  |
|  |  │ Rating: 7.2/10  |  2h 28m  |  Action        │      |  |
|  |  └────────────────────────────────────────────┘      |  |
|  |                                                      |  |
|  +------------------------------------------------------+  |
|                                                            |
|  INFO:                                                    |
|  A brief synopsis of the movie that explains the plot     |
|  and main characters. This text wraps across multiple   |
|  lines for easy reading on TV screens.                    |
|                                                            |
|  [ MORE LIKE THIS ]                                       |
|  [ Cast ]  [ Trailers ]  [ Reviews ]                      |
+------------------------------------------------------------+

Player Controls (auto-hide after 5s):
[ RESIZE ] [ PIP ] [ FULLSCREEN ] [ INFO ] [ FULLSCREEN ]
```

---

## Size Specifications

### Base Resolution: 1920x1080 (16:9)

| Element | Width | Height | Notes |
|---------|-------|--------|-------|
| Safe Area (16:9) | 1920px | 1080px | Avoid action bar areas |
| Status Bar | 1920px | 24-48px | TV status bar height |
| App Bar | 1920px | 56px | Including safe padding |
| Movie Poster | 240px x 360px | 2:3 aspect | Standard poster size |
| Player Height | 1920px | 420px | 16:9 aspect ratio maintained |
| Carousel Item | 280px x 420px | 2:3 aspect | With margin for spacing |
| Focus Indicator | 288px x 432px | 1.05x scale | Subtle zoom on focus |
| Category Tabs | min(120px, 20%) | 48px | Responsive min-width |
| Control Buttons | 48px x 48px | Square | Minimum touch target for D-pad |

### Responsive Breakpoints

| Viewport | Layout Adjustments |
|----------|-------------------|
| 1920x1080 (Base) | Full 3-column carousel, standard spacing |
| 1280x720 | 2-column carousel, reduced margins |
| 1024x576 | 1-column carousel, full-width items |
| 854x480 | Single column, scroll-based navigation |

### Density Considerations (dp -> px at 96dpi baseline)

```java
// Standard density conversions
float density = getResources().getDisplayMetrics().density;
int paddingDp = Math.round(16 * density);   // 16dp = 16px at mdpi
int iconSizeDp = Math.round(48 * density);  // 48dp = 48px at mdpi
int heightDp = Math.round(220 * density);   // 220dp player height
```

---

## JavaScript Navigation Implementation Guide

For hybrid/web-based TV apps that need D-pad navigation:

```javascript
/**
 * Smart TV D-pad Navigation Manager
 * Handles focus management for TV-optimized interfaces
 */
class TVDpadNavigator {
  constructor(options = {}) {
    this.options = {
      focusClass: 'tv-focused',
      focusDelay: 100, // ms for debounce
      focusScale: 1.05,
      ...options
    };
    this.focusedElement = null;
    this.init();
  }

  init() {
    // Keyboard event handling for D-pad
    document.addEventListener('keydown', this.handleKeyDown.bind(this));
    
    // Set initial focusable elements
    this.setFocusableElements();
    
    // Initial focus on first playable item
    this.focusFirstItem();
  }

  setFocusableElements() {
    // All interactive elements
    const focusableSelectors = [
      'button[data-dpad="true"]',
      'a[tabindex="0"]',
      '.movie-poster',
      '.category-tab',
      '.carousel-arrow',
      'input, select, textarea'
    ];
    
    this.focusableElements = Array.from(
      document.querySelectorAll(focusableSelectors.join(', '))
    );
    
    this.focusableElements.forEach(el => {
      el.setAttribute('tabindex', '0');
      el.setAttribute('data-dpad="true"', '');
    });
  }

  handleKeyDown(event) {
    const keyCodes = {
      UP: 38,
      DOWN: 40,
      LEFT: 37,
      RIGHT: 39,
      CENTER: 13, // Enter
      DPAD_UP: 19,
      DPAD_DOWN: 20,
      DPAD_LEFT: 21,
      DPAD_RIGHT: 22,
      DPAD_CENTER: 23
    };

    let handled = false;

    if ([keyCodes.UP, keyCodes.DPAD_UP].includes(event.keyCode)) {
      handled = this.navigateUp();
    } else if ([keyCodes.DOWN, keyCodes.DPAD_DOWN].includes(event.keyCode)) {
      handled = this.navigateDown();
    } else if ([keyCodes.LEFT, keyCodes.DPAD_LEFT].includes(event.keyCode)) {
      handled = this.navigateLeft();
    } else if ([keyCodes.RIGHT, keyCodes.DPAD_RIGHT].includes(event.keyCode)) {
      handled = this.navigateRight();
    } else if ([keyCodes.CENTER, keyCodes.DPAD_CENTER].includes(event.keyCode)) {
      handled = this.selectFocused();
    }

    if (handled) {
      event.preventDefault();
      event.stopPropagation();
    }
  }

  navigateUp() {
    // Move focus to previous item in vertical grid
    // Custom logic per UI section
    return this.focusPrevInGrid(-1);
  }

  navigateDown() {
    // Move focus to next item in vertical grid
    return this.focusNextInGrid(1);
  }

  navigateLeft() {
    // Horizontal navigation (carousel, tabs)
    const current = document.querySelector(`.${this.options.focusClass}`);
    if (current) {
      const prev = this.getPrevHorizontalSibling(current);
      if (prev) {
        this.setFocus(prev);
        return true;
      }
    }
    return false;
  }

  navigateRight() {
    const current = document.querySelector(`.${this.options.focusClass}`);
    if (current) {
      const next = this.getPrevHorizontalSibling(current, true);
      if (next) {
        this.setFocus(next);
        return true;
      }
    }
    return false;
  }

  selectFocused() {
    const focused = document.querySelector(`.${this.options.focusClass}`);
    if (focused) {
      focused.click();
      return true;
    }
    return false;
  }

  setFocus(element) {
    if (!element) return;

    // Remove previous focus
    if (this.focusedElement) {
      this.focusedElement.classList.remove(this.options.focusClass);
    }

    // Add focus styles
    element.classList.add(this.options.focusClass);
    this.focusedElement = element;

    // Ensure element is in viewport
    element.scrollIntoView({ block: 'nearest', inline: 'nearest' });

    // Announce to screen reader
    this.announceFocus(element);
  }

  focusFirstItem() {
    const first = this.focusableElements?.[0];
    if (first) this.setFocus(first);
  }

  getPrevHorizontalSibling(current, next = false) {
    // For horizontal carousel navigation
    const container = current.closest('.carousel-container');
    if (container) {
      const items = Array.from(container.querySelectorAll('[data-dpad="true"]'));
      const currentIndex = items.indexOf(current);
      const targetIndex = next ? currentIndex + 1 : currentIndex - 1;
      
      if (targetIndex >= 0 && targetIndex < items.length) {
        return items[targetIndex];
      }
    }
    return null;
  }

  focusPrevInGrid(direction = -1) {
    // Grid-based navigation (2D)
    const gridItems = Array.from(document.querySelectorAll('.movie-poster'));
    // Implementation depends on grid layout
    return true;
  }

  focusNextInGrid(direction = 1) {
    // Grid-based navigation (2D)
    return this.focusPrevInGrid(-1);
  }

  announceFocus(element) {
    // Create visually hidden element for screen readers
    let announcer = document.getElementById('tv-announcer');
    if (!announcer) {
      announcer = document.createElement('div');
      announcer.id = 'tv-announcer';
      announcer.style.position = 'absolute';
      announcer.style.left = '-10000px';
      announcer.setAttribute('aria-live', 'polite');
      document.body.appendChild(announcer);
    }
    
    const text = element.getAttribute('aria-label') || 
                 element.textContent?.trim() ||
                 element.getAttribute('title') || '';
    
    announcer.textContent = text;
  }
}

// Initialize on DOM ready
document.addEventListener('DOMContentLoaded', () => {
  window.tvNavigator = new TVDpadNavigator();
});

// Usage in HTML:
/*
<div class="movie-poster" data-dpad="true" tabindex="0" 
     aria-label="Los Juegos del Hambre: Amanecer en la Cosecha">
  <img src="poster.jpg" alt="Movie poster">
</div>

<button data-dpad="true" aria-label="Reproducir">Play</button>
*/
```

### Android Java D-pad Navigation Pattern (from MainActivity.java)

```java
@Override
public boolean dispatchKeyEvent(KeyEvent event) {
    if (event.getAction() == KeyEvent.ACTION_DOWN && isNavigationKey(event.getKeyCode())) {
        boolean controlsWereHidden = !arePlayerControlsVisible;
        boolean channelListHasFocus = channelList.hasFocus() || fullscreenChannelList.hasFocus();
        showPlayerControls();

        if (controlsWereHidden && !channelListHasFocus) {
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
```

---

## CSS Focus State Suggestions

### Core Focus Styles

```css
/* Root variables for theme consistency */
:root {
  --tv-bg-primary: #0D0D0D;
  --tv-bg-secondary: #1A1A1A;
  --tv-text-primary: #FFFFFF;
  --tv-text-secondary: #B3B3B3;
  --tv-accent-primary: #E50914;
  --tv-accent-secondary: #14F1E5;
  --tv-focus-glow: 3px 0 8px rgba(229, 9, 20, 0.7);
  --tv-focus-glow-bright: 4px 0 12px rgba(229, 9, 20, 0.9);
}

/* Base focus style */
[data-dpad="true"]:focus,
[data-dpad="true"].tv-focused {
  outline: none;
  position: relative;
  border: 3px solid var(--tv-accent-primary);
  box-shadow: var(--tv-focus-glow);
  transform: scale(1.05);
  transition: all 0.2s ease-out;
}

/* Movie poster focus state */
.movie-poster[data-dpad="true"]:focus {
  border-width: 4px;
  box-shadow: var(--tv-focus-glow-bright);
  transform: scale(1.08);
  z-index: 10;
}

/* Button focus state */
.tv-button[data-dpad="true"]:focus,
button[data-dpad="true"]:focus {
  background: var(--tv-accent-primary);
  color: #FFFFFF;
  box-shadow: 0 0 0 3px currentColor;
}

/* Carousel arrow focus state */
.carousel-arrow[data-dpad="true"]:focus {
  opacity: 1;
  visibility: visible;
  background: rgba(229, 9, 20, 0.9);
}

/* Category tab focus state */
.category-tab[data-dpad="true"]:focus {
  background: var(--tv-accent-primary);
  color: #FFFFFF;
  border-bottom: 3px solid var(--tv-accent-primary);
}

/* Input field focus state */
input[data-dpad="true"]:focus,
select[data-dpad="true"]:focus {
  border-color: var(--tv-accent-primary);
  box-shadow: 0 0 0 3px var(--tv-accent-primary);
}

/* Smooth transition for all focus states */
[data-dpad="true"] {
  transition: 
    border-color 0.2s ease,
    box-shadow 0.2s ease,
    transform 0.2s ease;
}

/* High-contrast mode support */
@media (prefers-contrast: high) {
  [data-dpad="true"]:focus {
    border-width: 5px;
    outline: 2px solid #FFFFFF;
  }
}

/* Reduced motion support */
@media (prefers-reduced-motion: reduce) {
  [data-dpad="true"] {
    transition: none;
  }
  
  [data-dpad="true"]:focus {
    transform: none;
  }
}

/* Focus trap for modal dialogs */
.focus-trap [data-dpad="true"]:focus {
  position: sticky;
  top: 20px;
}
```

### Animation Keyframes for Focus Effects

```css
@keyframes focus-pulse {
  0% { transform: scale(1); }
  50% { transform: scale(1.05); }
  100% { transform: scale(1); }
}

@keyframes focus-glow-pulse {
  0%, 100% { box-shadow: var(--tv-focus-glow); }
  50% { box-shadow: var(--tv-focus-glow-bright); }
}

[data-dpad="true"]:focus .play-icon {
  animation: focus-pulse 1s infinite ease-in-out;
}
```

---

## APK Integration Instructions

### Android TV APK Structure

```
app/
├── src/
│   └── main/
│       ├── java/com/jimjeam/canalesplayer/
│       │   ├── MainActivity.java          # Main activity with D-pad handling
│       │   ├── Channel.java             # Data model for movies/channels
│       │   └── MovieAdapter.java          # Custom ListView adapter
│       ├── res/
│       │   ├── layout/
│       │   │   ├── activity_main.xml      # Base layout (already exists)
│       │   │   └── movie_list_item.xml    # NEW: Movie item layout
│       │   ├── drawable/
│       │   │   ├── focus_background.xml   # NEW: Focus indicator drawable
│       │   │   └── player_control_background.xml
│       │   └── values/
│       │       └── tv_extras.xml          # NEW: TV-specific dimensions
│       └── assets/
│           └── channels.m3u               # Movie list source
└── build.gradle
```

### 1. Create movie_list_item.xml

```xml
<!-- res/layout/movie_list_item.xml -->
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="wrap_content"
    android:layout_height="wrap_content"
    android:layout_margin="8dp"
    android:orientation="vertical"
    android:focusable="true"
    android:clickable="true">

    <ImageView
        android:id="@+id/moviePoster"
        android:layout_width="200dp"
        android:layout_height="300dp"
        android:scaleType="centerCrop"
        android:contentDescription="@string/movie_poster" />

    <TextView
        android:id="@+id/movieTitle"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:layout_marginTop="8dp"
        android:textColor="#FFFFFF"
        android:textSize="14sp"
        android:maxLines="2"
        android:ellipsize="end" />

    <TextView
        android:id="@+id/movieInfo"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:textColor="#B3B3B3"
        android:textSize="12sp" />

</LinearLayout>
```

### 2. Create focus_background.xml

```xml
<!-- res/drawable/focus_background.xml -->
<shape xmlns:android="http://schemas.android.com/apk/res/android">
    <solid android:color="@android:color/transparent" />
    <stroke
        android:width="4dp"
        android:color="#E50914" />
    <corners android:radius="8dp" />
</shape>
```

### 3. Update activity_main.xml

Add to existing layout:

```xml
<!-- Add focusable attribute to list items -->
<ListView
    android:id="@+id/channelList"
    android:layout_width="match_parent"
    android:layout_height="0dp"
    android:layout_weight="1"
    android:choiceMode="singleChoice"
    android:divider="@android:color/transparent"
    android:dividerHeight="0dp"
    android:cacheColorHint="@android:color/transparent" />
```

### 4. Update MainActivity.java for Movie Navigation

```java
// Add to existing MainActivity.java
private static final int MOVIE_GRID_SPAN = 5; // Movies per row on TV

@Override
public boolean dispatchKeyEvent(KeyEvent event) {
    if (event.getAction() == KeyEvent.ACTION_DOWN) {
        switch (event.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
                return handleHorizontalNavigation(-1);
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                return handleHorizontalNavigation(1);
            case KeyEvent.KEYCODE_DPAD_UP:
                return handleVerticalNavigation(-1);
            case KeyEvent.KEYCODE_DPAD_DOWN:
                return handleVerticalNavigation(1);
        }
    }
    return super.dispatchKeyEvent(event);
}

private boolean handleHorizontalNavigation(int direction) {
    View focused = getCurrentFocus();
    if (focused == null) return false;

    // Handle carousel navigation
    if (focused.getId() == R.id.categoryContainer) {
        return navigateCategoryTabs(direction);
    }

    return true;
}

private boolean navigateCategoryTabs(int direction) {
    // Implementation for horizontal category tab navigation
    return true;
}
```

### 5. Build Configuration (AndroidManifest.xml)

Ensure TV support:

```xml
<uses-feature
    android:name="android.software.leanback"
    android:required="false" />

<activity
    android:name=".MainActivity"
    android:exported="true"
    android:screenOrientation="fullSensor">
    <intent-filter>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="android.intent.category.LAUNCHER" />
        <category android:name="android.intent.category.LEANBACK_LAUNCHER" />
    </intent-filter>
</activity>
```

### 6. Building the APK

```bash
# From project root
./gradlew assembleRelease

# APK will be at:
app/build/outputs/apk/release/app-release-unsigned.apk

# For signing (required for installation):
# Use Android Studio or:
./gradlew build
```

### 7. Installing on Android TV

```bash
# Using adb
adb install -r app/build/outputs/apk/release/app-release-unsigned.apk

# Or via USB storage:
# 1. Copy APK to USB drive
# 2. On Android TV: Settings > Device Preferences > About > Build Number (7 times)
# 3. Settings > Security & Privacy > Install from USB
# 4. Select APK from USB
```

---

## Testing Checklist

### D-pad Navigation Testing
- [ ] All focusable elements reachable via arrow keys
- [ ] Focus order follows visual hierarchy (left-to-right, top-to-bottom)
- [ ] Category tabs wrap correctly (last tab -> first tab)
- [ ] Carousel items scrollable with left/right
- [ ] Center button activates focused element
- [ ] Focus visible from 10ft viewing distance

### Responsive Testing
- [ ] 1920x1080: Full carousel, all elements fit
- [ ] 1280x720: Reduced margins, 2-column view
- [ ] 4K (3840x2160): Text crispness, no pixelation

### Accessibility Testing
- [ ] Screen reader announces correctly on focus
- [ ] High contrast mode supported
- [ ] Reduced motion preference respected
- [ ] Touch exploration disabled for TV mode

---

## Component Library Reference

### Focus Indicator Component (CSS)

```css
.tv-focus-indicator {
  position: relative;
  padding: 8px;
  background: rgba(229, 9, 20, 0.1);
  border-radius: 8px;
  border: 2px solid transparent;
  transition: all 0.2s ease;
}

.tv-focus-indicator:focus-visible {
  border-color: #E50914;
  box-shadow: 0 0 0 3px rgba(229, 9, 20, 0.5);
  background: rgba(229, 9, 20, 0.15);
}
```

### HTML Usage Example

```html
<div class="movie-card tv-focus-indicator" 
     tabindex="0" 
     role="button"
     aria-label="Reproducir: Los Juegos del Hambre">
  <img src="poster.jpg" alt="Movie poster" loading="lazy">
  <h3>Movie Title</h3>
  <span>2026 • 2h 28m</span>
</div>
```

---

## Files Reference

| File Path | Purpose |
|-----------|---------|
| `SMART_TV_DESIGN_SPEC.md` | This specification document |
| `css/tv-focus.css` | Focus state styles (create alongside estilos.css) |
| `res/layout/movie_list_item.xml` | Movie item layout for ListView |
| `res/drawable/focus_background.xml` | Focus indicator drawable |
| `res/values/tv_extras.xml` | TV-specific dimension values |

---

## Implementation Notes

1. **Performance**: Use ViewHolder pattern for ListView items to prevent lag during D-pad navigation

2. **Memory**: Lazy load images using Glide/Picasso with proper cache configuration

3. **Playback**: Release ExoPlayer resources in `onStop()` and pause in Picture-in-Picture mode

4. **Navigation**: Consider using `RecyclerView` with `GridLayoutManager` for better performance over `ListView` in modern apps

5. **Accessibility**: Always include `android:contentDescription` for images and logical reading order for screen readers

---

*Document created: 2026-12-03*
*Based on analysis of: MainActivity.java, activity_main.xml, peliculas.html, estilos.css, downloader-by-aftvnews.apk structure*