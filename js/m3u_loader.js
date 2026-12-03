// Inject Responsive Styles
if (!document.getElementById('responsive-grid-style')) {
    const style = document.createElement('style');
    style.id = 'responsive-grid-style';
    style.textContent = `
      .video-grid-responsive {
        list-style-type: none;
        display: grid;
        grid-template-columns: repeat(3, 1fr); /* Mobile default */
        gap: 10px;
        padding: 0;
      }
      @media (min-width: 768px) {
        .video-grid-responsive {
          grid-template-columns: repeat(4, 1fr);
        }
      }
      @media (min-width: 992px) {
        .video-grid-responsive {
          grid-template-columns: repeat(6, 1fr);
        }
      }
    `;
    document.head.appendChild(style);
}

document.addEventListener('DOMContentLoaded', () => {
    const M3U_URLS = [
        'https://raw.githubusercontent.com/TVPRO20/Newpelis22/master/pelis22.m3u',
        'https://raw.githubusercontent.com/Socket80/Peliculas/ae80e09613c02c66b2134b70d768e0f5dfa54aea/m3u',
        'https://raw.githubusercontent.com/santiagoalanezrocha55-ai/Lista-pelis-m3u/main/Peliculas'
    ];
    const ITEMS_PER_PAGE = 27;
    let allVideos = [];
    let currentIndex = 0;
    let isFetched = false;

    const galleryContainer = document.getElementById('dynamic-gallery-container');
    const loadMoreBtn = document.getElementById('load-more-btn');
    const toggleBtn = document.getElementById('toggle-dynamic-gallery');
    const wrapper = document.getElementById('dynamic-gallery-wrapper');

    // Create Grid Container with Responsive Class
    const gridList = document.createElement('ul');
    gridList.id = 'video_navigation_dynamic';
    gridList.className = 'video-grid-responsive'; // Use the responsive class
    
    if (galleryContainer) {
        galleryContainer.appendChild(gridList);
    }

    async function fetchAndParseM3U() {
        if (isFetched) return;

        if (toggleBtn) {
            toggleBtn.textContent = '⏳ Cargando...';
            toggleBtn.disabled = true;
        }

        try {
            let text;
            let lastError = null;

            for (const url of M3U_URLS) {
                try {
                    try {
                        const response = await fetch(url);
                        if (!response.ok) throw new Error('Network response was not ok');
                        text = await response.text();
                    } catch (errorA) {
                        console.warn(`Falló Plan A (${url}). Intentando Plan B proxy...`, errorA);
                        const M3U_URL_PLAN_B = 'https://api.allorigins.win/raw?url=' + encodeURIComponent(url);
                        const responseB = await fetch(M3U_URL_PLAN_B);
                        if (!responseB.ok) throw new Error('Network response was not ok en Plan B');
                        text = await responseB.text();
                    }

                    parseM3U(text);
                    isFetched = true;
                    if (toggleBtn) {
                        toggleBtn.textContent = '📂 Ocultar Catálogo';
                        toggleBtn.disabled = false;
                    }
                    return; // Success
                } catch (error) {
                    lastError = error;
                    console.warn(`Error con URL ${url}, intentando siguiente...`, error);
                }
            }

            // All URLs failed
            throw lastError;
        } catch (error) {
            console.error('Error fetching M3U:', error);
            if (galleryContainer) {
                galleryContainer.innerHTML = '<p class="text-white text-center">Error al cargar la lista de películas.</p>';
            }
            if (toggleBtn) {
                toggleBtn.textContent = '❌ Error';
            }
        }
    }

    function parseM3U(data) {
        const lines = data.split('\n');
        let currentVideo = {};

        lines.forEach(line => {
            line = line.trim();
            if (line.startsWith('#EXTINF:')) {
                const logoMatch = line.match(/tvg-logo="([^"]*)"/);
                if (logoMatch) currentVideo.logo = logoMatch[1];

                const titleParts = line.split(',');
                if (titleParts.length > 1) {
                    currentVideo.title = titleParts.slice(1).join(',').trim();
                }
            } else if (line.length > 0 && !line.startsWith('#')) {
                currentVideo.url = line;
                if (currentVideo.url && currentVideo.title) {
                    allVideos.push(currentVideo);
                }
                currentVideo = {}; 
            }
        });

        loadMoreVideos();
    }

    function loadMoreVideos() {
        const nextBatch = allVideos.slice(currentIndex, currentIndex + ITEMS_PER_PAGE);

        if (nextBatch.length === 0) {
            if (loadMoreBtn) loadMoreBtn.style.display = 'none';
            return;
        }

        nextBatch.forEach(video => {
            const li = document.createElement('li');
            li.className = 'cursor-pointer';
            
            const img = document.createElement('img');
            img.src = video.logo || 'https://via.placeholder.com/150x225?text=No+Image';
            img.alt = video.title;
            img.className = 'img_video_nav img-thumbnail w-100'; // w-100 to fill the grid cell
            
            // Optional: Maintain aspect ratio if needed, though w-100 usually handles it in grid
            // img.style.aspectRatio = '2/3'; 
            
            li.onclick = () => {
                // Get the video player element (the actual video tag with id="video")
                const videoPlayer = document.getElementById('video');
                const videoContainer = document.getElementById('videos');
                
                if (videoPlayer) {
                    // Update the source element inside the video tag
                    const sourceElement = videoPlayer.querySelector('source');
                    if (sourceElement) {
                        sourceElement.src = video.url;
                    }
                    // Also set src directly on video element for compatibility
                    videoPlayer.src = video.url;
                    
                    // Load and play the video
                    videoPlayer.load();
                    videoPlayer.play().catch(err => console.log('Autoplay prevented:', err));
                    
                    // Scroll to the video container
                    if (videoContainer) {
                        videoContainer.scrollIntoView({behavior: 'smooth', block: 'center'});
                    } else {
                        videoPlayer.scrollIntoView({behavior: 'smooth', block: 'center'});
                    }
                } else if (typeof videoUrl === 'function') {
                    // Fallback to videoUrl function if it exists
                    videoUrl(video.url);
                    document.getElementById('videos')?.scrollIntoView({behavior: 'smooth'});
                } else {
                    console.error('Video player #video not found');
                }
            };
            
            li.appendChild(img);
            gridList.appendChild(li);
        });

        currentIndex += ITEMS_PER_PAGE;

        if (currentIndex >= allVideos.length) {
            if (loadMoreBtn) loadMoreBtn.style.display = 'none';
        }
    }

    // Add APK Download Section
    if (wrapper && wrapper.parentElement) {
        const appSection = document.createElement('section');
        appSection.className = 'my-3 p-3 rounded text-center';
        appSection.style.cssText = 'background:rgba(20,24,44,.95);color:#e5e7eb;border:1px solid rgba(245,158,11,.45);';

        const appHeading = document.createElement('h5');
        appHeading.textContent = '📱 Aplicación Android IPTV';

        const appDesc = document.createElement('p');
        appDesc.textContent = 'Descarga la app oficial para ver canales y películas en tu móvil.';

        const appDownloadLink = document.createElement('a');
        appDownloadLink.href = 'https://pelisplaya.net/CanalesPlayer.apk';
        appDownloadLink.download = 'CanalesPlayer.apk';
        appDownloadLink.className = 'btn btn-success fw-bold';
        appDownloadLink.textContent = '⬇️ Descargar app Android (APK)';

        appSection.appendChild(appHeading);
        appSection.appendChild(appDesc);
        appSection.appendChild(appDownloadLink);
        wrapper.parentElement.insertBefore(appSection, wrapper);
    }

    // Toggle Logic
    if (toggleBtn && wrapper) {
        toggleBtn.addEventListener('click', () => {
            if (wrapper.style.display === 'none') {
                wrapper.style.display = 'block';
                if (!isFetched) {
                    fetchAndParseM3U();
                } else {
                    toggleBtn.textContent = '📂 Ocultar Catálogo';
                }
            } else {
                wrapper.style.display = 'none';
                toggleBtn.textContent = '📂 Mostrar Catálogo Completo';
            }
        });
    }

    if (loadMoreBtn) {
        loadMoreBtn.addEventListener('click', loadMoreVideos);
    }

    // Auto-load on page load if container exists
    if (toggleBtn && wrapper) {
        fetchAndParseM3U();
    }
});
