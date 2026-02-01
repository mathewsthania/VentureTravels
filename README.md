# Venture Travels

<img width="300" height="300" alt="VentureTravelsLogo2" src="https://github.com/user-attachments/assets/83bcf276-d2f9-4dff-b084-160af4b4bcf0" />

---
### Overview of App
**Venture Travels** is a modern Android mobile application designed to simplify travel planning. The app combines multiple travel-related features such as itinerary management, destination discovery, currency conversion, and weather updates into one easy-to-use platform. Using AI-driven suggestions, users can receive personalized itineraries, travel tips, and recommendations based on their preferences, and location.
The app reduces the need for multiple travel applications by offering a complete solution that works both online and offline. Its intuitive interface, multilingual support, and AI integration make it a practical travel companion for local and international travellers.

---

<img width="8000" height="5062" alt="header_1" src="https://github.com/user-attachments/assets/fdaee6e4-f169-4658-b9fc-06f60b4a1080" />

---

### Purpose of App
Venture Travels is an innovative application designed specifically to simplify the entire travel experience. It combines the functionality of multiple travel tools, such as itinerary management, weather forecasts, currency conversion, and packing lists, all into one. Unlike traditional apps that have one core focus. 

<br>

**Purpose and main objectives**
- Personalise the travel planning process using AI-driven recommendations.
-	Reduce time and stress associated with planning and organising trips.
-	Create personalised itineraries based on preferences, locations, and dates.
-	Support offline access to essential tools such as maps and itineraries.
-	Support inclusivity with multi-language and multi-currency options.

---

### Design Considerations
Venture Travels was built with a focus on simplicity, accessibility, usability, scalability, and user engagement. Mock-ups were also developed using Figma and Canva emphasising intuitive navigation and clean visual flow. The following considerations guided the apps design and development:

<br>

**User-Centered Design**
The user interfaces were designed using a clean, minimalistic, and intuitive layout to ensure smooth navigation. This included:
<br>
- Consistent colour schemes.
- Clear labels, and icons.
- Consistent fonts.

<br>

**Requirements**
<br>
The app focuses on essential functional requirements such as account registration, itinerary creation, notifications, weather forecasts, packing checklists and downloaded maps. The non-functional requirements ensure the apps speed, reliability, and data security (pages load within 5-10 seconds, search results return within 10 seconds, secure password hashing and firebase authentication etc.)

<br>

**Navigation Bar Design**
<br>
The navigation bar was designed to be quick and easy to use.
- The bottom nav provides quick and direct access to Home, Tools, Itinerary, Create an Itinerary button, Maps Button, and Profile.

<br>

**Interactive Design Elements**
<br>
- AI Suggestions: Dynamic cards adapt to the users interests and creates a sense of smart interactivity.
- Micro-interactions: Heart icons that turn pink when tapped, loading animations and checklist ticking off.
- Offline design: Clear offline design indicators.

<br>

**Purpose and main objectives**
<br>
- Personalise the travel planning process using AI-driven recommendations.
-	Reduce time and stress associated with planning and organising trips.
-	Create personalised itineraries based on preferences, locations, and dates.
-	Support offline access to essential tools such as maps and itineraries.
-	Support inclusivity with multi-language and multi-currency options.

---

### GitHub and Version Control
GitHub was an essential tool for Venture Travels as it was used for collaborative development and version tracking, among all team members. Each group member created separate branches for each specific page or section that they were given to do. This helped us separate and divide the work evenly. 
The branches were then merged together, through pull requests.

<br>

**Repository Workflow**
1.	Clone the project:
    [https://github.com/VCCT-PROG7314-2025-G2/ST10312227.VentureTravels.git]

2.	Create a new feature branch
- [git checkout –b feature/welcomepages/thania]
- [git checkout –b  feature/homepage/keenia]
- [git checkout –b  feature/checklist/thando]
- [git checkout –b  feature/tools-section/kresen]

4.	Commit and push
- git commit 
- git push origin 

GitHub also ensured teamwork, allowing team members to:
- Clone and push changes using branches.
- Review pull requests before merging.
- Track revisions and revert to previous versions

---

### Key Features
- **User Authentication:** Secure login with Email/Password or via Google, Facebook, or GitHub.
- **Biometric Login:** Optional fingerprint and facial recognition for secure access.
- **Offline Mode:** Access itineraries and downloaded maps without internet.
- **•	AI Smart Itinerary Builder:** Generates AI-suggested itineraries/ travel plans and adjusts based on location, dates, weather, and budget.
- **Currency Converter:** Provides real-time exchange rates for multiple currencies.
- **Weather Forecast:** Displays 5-day forecasts, humidity, sunrise/sunset, and precipitation for searched destinations.
- **Packing Checklist:** Smart list generation with AI-powered item suggestions.
- **Favourites:** Favourite and organise restaurants, attractions, and activities for specific destinations.
- **Notifications:**: Sends reminders and alerts for upcoming trips and weather changes.
- **Multi-language Support:** Includes English, Afrikaans, isiZulu, Spanish, French, Italian, and Dutch.

---

<img width="8000" height="5062" alt="header_2" src="https://github.com/user-attachments/assets/63f02952-7a0d-4b9d-a8f1-4ef90eff207f" />

**Tools Page**, showing all the app’s core utilities, including the Weather Forecast, Currency Converter, Offline Maps, and Packing Checklist. This design emphasizes an intuitive layout and vibrant color scheme, allowing users to access essential travel tools quickly and seamlessly within a unified interface.

---

## Tech Stack

| Layer | Technology |
|-------|-------------|
| **Kotlin** | Primary Programming language (Kotlin, XML UI) |
| **Android Studio** | IDE (Compiler) |
| **Firebase Authentication** | User authentication and authorisation |
| **Firebase Firestore** | Real-time Data Synchronization and storage |
| **APIs** | AiApi, AiItineraryApiService, AiRetrofitClient, OpenAi, CurrencyApiService, OpenAiService, WeatherApiService|
| **AI Integration** | Custom recommendation logic using user preferences and travel data |
| **Version Control** | Git & GitHub |
| **Design Tools** | Figma, Canva, Draw.io, |

---

### API KEYS
- API keys for:
  - [OpenWeatherMap](https://openweathermap.org/api)
  - [Google Places API](https://developers.google.com/maps)
  - [ExchangeRate API](https://exchangerate.host/)
  - [Travelport API](https://developer.travelport.com/)

---

## Architecture & Data Flow

- **Modular structure** with separate fragments for Home, Tools, Itinerary, and Profile.
- **API Integration Layer** for fetching live data (weather, attractions, exchange rates).
- **Firestore Database** for user data, preferences, itineraries, and offline maps.
- **Offline caching** for downloaded content using local storage.
  
Refer to the UML and API Design Diagrams in the `/docs` folder for detailed visual references.

---

<img width="8000" height="5062" alt="header_3" src="https://github.com/user-attachments/assets/7083e965-ea4f-41cf-9bd8-7b287a1d1c77" />

---

## Data Model Overview

| Data Type | Description |
|------------|-------------|
| User | Stores user info, authentication details, preferences |
| Itinerary | Day-by-day AI-generated travel plan |
| Saved Trips | Lists of favorited activities and restaurants |
| Offline Maps | Downloaded map data (GeoJSON) |
| Packing Checklist | Categorized list of items with completion state |
| App Preferences | Language, currency, notifications, units, theme |

---

## How to Use the App
*Follow these simple steps to set up and run the Venture Travels app.*
1. **Clone the repository**
   [https://github.com/VCCT-PROG7314-2025-G2/ST10312227.VentureTravels.git]
2. Open Android Studio.
3. "File" --> "New" --> "Project from Version Control.."
4. Paste the URL and click "Clone".
5. The app will be ready to run.
6. Build and run the app on the emulator.

---

## **Youtube link:https://www.youtube.com/watch?v=-181uAeHesE **

---

## **Collaborators**
- **Thando Fredericks**
- **Thania Mathews** 
- **Keenia Geemooi**
- **Kresen Naicker**

---
