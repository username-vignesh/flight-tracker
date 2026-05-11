    <script>
        const map = L.map('map').setView([20, 0], 2);
        L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png').addTo(map);
        let markers = L.layerGroup().addTo(map);

        const countryColors = {
            "United States": "#3C3B6E",
            "Germany": "#000000",
            "France": "#002395",
            "United Kingdom": "#CF142B",
            "India": "#FF9933",
            "Default": "#3388ff"
        };

        const airlineNames = {
            // North America
            "AAL": "American Airlines",
            "DAL": "Delta Air Lines",
            "UAL": "United Airlines",
            "SWA": "Southwest Airlines",
            "JBU": "JetBlue Airways",
            "ASA": "Alaska Airlines",
            "WJA": "WestJet",
            // Europe
            "BAW": "British Airways",
            "DLH": "Lufthansa",
            "AFR": "Air France",
            "RYR": "Ryanair",
            "EZY": "EasyJet",
            "KLM": "KLM Royal Dutch",
            "IBE": "Iberia",
            "SWR": "Swiss Air",
            "THY": "Turkish Airlines",
            // Middle East / Asia / Others
            "UAE": "Emirates",
            "QTR": "Qatar Airways",
            "ETD": "Etihad Airways",
            "AIC": "Air India",
            "ANA": "All Nippon Airways",
            "CPA": "Cathay Pacific",
            "QFA": "Qantas",
            "SQP": "Singapore Airlines"
        };

        function getAirline(callsign) {
            if (!callsign || callsign.trim() === "") return "Private/General Aviation";

            // Trim the callsign and get the first 3 characters
            const code = callsign.trim().substring(0, 3).toUpperCase();

            // Check if the code exists in our airlineNames dictionary
            return airlineNames[code] || "Commercial/Other";
        }

        function toggleTheme() {
            const body = document.body;
            const btn = document.getElementById('themeToggle');
            body.classList.toggle('dark-mode');

            if (body.classList.contains('dark-mode')) {
                btn.innerText = "Light Mode";
            } else {
                btn.innerText = "ðŸŒ™ Dark Mode";
            }
            // Add this to your JS toggle function to switch map styles
            if (body.classList.contains('dark-mode')) {
                L.tileLayer('https://{s}.basemaps.cartocdn.com/dark_all/{z}/{x}/{y}{r}.png').addTo(map);
            } else {
                L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png').addTo(map);
            }
        }

        async function updateMap() {
            const country = document.getElementById('countryInput').value;
            const response = await fetch(`/api/flights?country=${country}`);
            const flights = await response.json();

            // Update Count
            if (flights.length === 0) {
                document.getElementById('flightCount').innerText = "0 (No flights found)";
            } else {
                document.getElementById('flightCount').innerText = flights.length;
            }

            // Clear old markers
            markers.clearLayers();

            // <b>Origin:</b> ${f.originCountry}<br>
            //             <b>Altitude:</b> ${altFeet.toLocaleString()} ft<br>
            //             <b>Speed:</b> ${speedMPH} mph<br>
            //             <small style="color: gray;">ICAO: ${f.icao24.toUpperCase()}</small>
            // const altFeet = Math.round(f.altitude * 3.281);
            //         const speedMPH = Math.round(f.velocity * 2.23694);

            // Add new markers
            flights.forEach(f => {
                if (f.latitude && f.longitude) {
                    const color = countryColors[f.originCountry] || countryColors["Default"];
                    const airlineName = getAirline(f.callsign);

                    // 1. Create the Airplane SVG with dynamic rotation and color
                    const airplaneIcon = L.divIcon({
                        html: `
                <svg width="25" height="25" viewBox="0 0 512 512" 
                     style="transform: rotate(${f.trueTrack}deg); fill: ${color}; stroke: white; stroke-width: 10px;">
                    <path d="M448 336v-40L288 192V72c0-39.8-32.2-72-72-72s-72 32.2-72 72v120L16 296v40l160-48v112l-48 24v40l80-24 80 24v-40l-48-24V288l160 48z"/>
                </svg>`,
                        className: 'plane-icon', // Use this for CSS styling
                        iconSize: [25, 25],
                        iconAnchor: [12, 12]
                    });

                    // 2. Create the Popup Content (same as before)
                    const altFeet = Math.round(f.altitude * 3.281).toLocaleString();
                    const speedMPH = Math.round(f.velocity * 2.23694);

                    const popupContent = `
            <div style="min-width: 150px;">
                <b style="font-size: 14px; color: ${color};">${f.callsign || 'Unknown'}</b><br>
                <span style="font-size: 11px; color: #666; font-weight: bold;">${airlineName}</span>
                <hr style="margin: 5px 0;">
                <b>Heading:</b> ${Math.round(f.trueTrack)}Â°<br>
                <b>Origin:</b> ${f.originCountry}<br>
                <b>Altitude:</b> ${altFeet} ft<br>
                <b>Speed:</b> ${speedMPH} mph<br>
            </div>
        `;

                    // 3. Add to map as a Marker
                    L.marker([f.latitude, f.longitude], { icon: airplaneIcon })
                        .bindPopup(popupContent)
                        .addTo(markers);
                }
            });
        }

        // Initial Load
        setInterval(updateMap, 120000);
        updateMap();
    </script>
