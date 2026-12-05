<!DOCTYPE html>
<html lang="tr">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0" />
<title>Fiat Linea 2012 - Tam Arayüz ve 2. Sayfa Navigasyon</title>
<style>
* {
box-sizing: border-box;
margin: 0;
padding: 0;
font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif;
user-select: none;
}
​html, body {
width: 100%;
height: 100%;
background: #060911;
color: #ffffff;
overflow: hidden;
}
​.app-viewport {
position: relative;
width: 100vw;
height: 100vh;
overflow: hidden;
background: #0b111a;
}
​/* Sayfa sistemi */
.page {
position: absolute;
inset: 0;
width: 100%;
height: 100%;
transition: transform 0.35s cubic-bezier(0.22, 1, 0.36, 1), opacity 0.3s ease;
}
​.page.hidden-right {
transform: translateX(100%);
opacity: 0;
pointer-events: none;
}
​.page.hidden-left {
transform: translateX(-100%);
opacity: 0;
pointer-events: none;
}
​.page.active {
transform: translateX(0);
opacity: 1;
pointer-events: auto;
}
​/* 1. Sayfa: İkinci görsel sahnesi (sisli gökyüzü, şehir silüeti, yeşil yan alanlar, yol) */
#page-home {
background: linear-gradient(180deg, #8fa3ad 0%, #c6d2d7 42%, #3a4a54 45%, #222c33 100%);
}
​.sky-fog {
position: absolute;
top: 0;
left: 0;
right: 0;
height: 45%;
background: linear-gradient(180deg, #98abb4 0%, #c7d2d6 68%, #dce4e7 100%);
z-index: 1;
overflow: hidden;
}
​.city-horizon {
position: absolute;
bottom: 0;
left: 50%;
transform: translateX(-50%);
width: 72%;
height: 105px;
display: flex;
align-items: flex-end;
justify-content: center;
gap: 5px;
opacity: 0.34;
filter: blur(1.4px);
}
​.bldg {
background: #556771;
border-top-left-radius: 2px;
border-top-right-radius: 2px;
}
​.fog-band {
position: absolute;
left: 0;
right: 0;
bottom: -14px;
height: 36px;
background: linear-gradient(180deg, rgba(220, 228, 231, 0.15) 0%, rgba(220, 228, 231, 0.85) 100%);
filter: blur(4px);
}
​.terrain-left,
.terrain-right {
position: absolute;
top: 44.5%;
bottom: 0;
width: 36%;
z-index: 2;
}
​.terrain-left {
left: 0;
background: linear-gradient(135deg, #2d6a2e 0%, #3d7f36 52%, #234c25 100%);
clip-path: polygon(0 0, 100% 0, 22% 100%, 0 100%);
}
​.terrain-right {
right: 0;
background: linear-gradient(225deg, #2d6a2e 0%, #3d7f36 52%, #234c25 100%);
clip-path: polygon(0 0, 100% 0, 100% 100%, 78% 100%);
}
​.road-stage {
position: absolute;
top: 44.5%;
left: 0;
right: 0;
bottom: 0;
z-index: 3;
overflow: hidden;
}
​.asphalt {
position: absolute;
inset: 0;
background: linear-gradient(180deg, #566670 0%, #3b4852 35%, #252e36 100%);
clip-path: polygon(45.6% 0%, 54.4% 0%, 89% 100%, 11% 100%);
}
​.edge-line {
position: absolute;
top: 0;
bottom: 0;
width: 3px;
background: rgba(245, 248, 250, 0.88);
}
​.edge-line.left {
left: 46.2%;
transform: rotate(-17.8deg);
transform-origin: top center;
}
​.edge-line.right {
right: 46.2%;
transform: rotate(17.8deg);
transform-origin: top center;
}
​.center-divider {
position: absolute;
top: 0;
bottom: 0;
left: 50%;
transform: translateX(-50%);
width: 4px;
background: rgba(242, 246, 249, 0.82);
}
​.dash-column {
position: absolute;
top: 0;
bottom: 0;
width: 5px;
display: flex;
flex-direction: column;
align-items: center;
justify-content: space-between;
padding: 18px 0 110px;
}
​.dash-column.left {
left: 48.1%;
transform: rotate(-8.8deg);
transform-origin: top center;
}
​.dash-column.right {
right: 48.1%;
transform: rotate(8.8deg);
transform-origin: top center;
}
​.road-dash {
width: 4px;
border-radius: 2px;
background: rgba(255, 255, 255, 0.9);
transition: transform 0.1s linear;
}
​/* Üst bilgi ve butonlar */
.hud-top {
position: relative;
z-index: 10;
display: flex;
justify-content: space-between;
align-items: flex-start;
padding: 24px 30px 0;
}
​.vehicle-meta .eyebrow {
font-size: 11px;
font-weight: 700;
letter-spacing: 1.8px;
color: rgba(255, 255, 255, 0.82);
margin-bottom: 4px;
text-shadow: 0 1px 4px rgba(0, 0, 0, 0.3);
}
​.vehicle-meta .model {
font-size: 34px;
font-weight: 700;
line-height: 1.1;
color: #ffffff;
text-shadow: 0 2px 10px rgba(0, 0, 0, 0.35);
}
​.vehicle-meta .details {
margin-top: 6px;
font-size: 13px;
color: rgba(255, 255, 255, 0.86);
text-shadow: 0 1px 5px rgba(0, 0, 0, 0.35);
}
​.action-bar {
display: flex;
align-items: center;
gap: 10px;
flex-wrap: wrap;
}
​.hud-btn {
border: none;
border-radius: 12px;
padding: 11px 18px;
font-size: 13px;
font-weight: 600;
color: #ffffff;
cursor: pointer;
backdrop-filter: blur(10px);
transition: transform 0.14s ease, filter 0.14s ease;
}
​.hud-btn:hover {
filter: brightness(1.06);
}
​.hud-btn:active {
transform: scale(0.97);
}
​.btn-edit {
background: rgba(74, 90, 102, 0.78);
}
​.btn-test {
background: linear-gradient(135deg, #1677c7 0%, #0d528e 100%);
box-shadow: 0 4px 14px rgba(22, 119, 199, 0.42);
}
​.btn-reset {
background: rgba(168, 35, 42, 0.9);
box-shadow: 0 4px 14px rgba(168, 35, 42, 0.32);
}
​.btn-nav-page {
background: rgba(15, 23, 36, 0.88);
border: 1px solid rgba(255, 255, 255, 0.2);
}
​/* Merkez hız göstergesi */
.speed-badge {
position: relative;
z-index: 10;
margin: 12px auto 0;
width: 156px;
padding: 9px 18px;
border-radius: 999px;
background: rgba(34, 48, 59, 0.72);
border: 1px solid rgba(255, 255, 255, 0.24);
text-align: center;
font-size: 25px;
font-weight: 700;
letter-spacing: 0.4px;
backdrop-filter: blur(8px);
box-shadow: 0 6px 18px rgba(0, 0, 0, 0.22);
}
​/* Araç yerleşimi */
.car-anchor {
position: absolute;
left: 50%;
bottom: 124px;
transform: translateX(-50%);
z-index: 8;
display: flex;
flex-direction: column;
align-items: center;
}
​.car-svg {
width: 265px;
height: auto;
filter: drop-shadow(0 16px 20px rgba(0, 0, 0, 0.42));
}
​.ground-shadow {
width: 220px;
height: 22px;
margin-top: -14px;
border-radius: 50%;
background: rgba(0, 0, 0, 0.52);
filter: blur(6px);
}
​/* Alt 4'lü telemetri paneli */
.telemetry-grid {
position: absolute;
left: 22px;
right: 22px;
bottom: 18px;
z-index: 10;
display: grid;
grid-template-columns: repeat(4, 1fr);
gap: 14px;
}
​.telemetry-box {
background: rgba(15, 22, 30, 0.84);
border: 1px solid rgba(255, 255, 255, 0.08);
border-radius: 16px;
padding: 15px 16px;
text-align: center;
backdrop-filter: blur(12px);
}
​.telemetry-val {
font-size: 23px;
font-weight: 700;
color: #ffffff;
margin-bottom: 4px;
}
​.telemetry-lbl {
font-size: 11px;
font-weight: 600;
letter-spacing: 1.15px;
color: rgba(255, 255, 255, 0.56);
}
​/* 2. Sayfa: Navigasyon ekranı */
#page-navigation {
background: #0c131d;
display: flex;
flex-direction: column;
padding: 24px 28px;
gap: 18px;
}
​.nav-top {
display: flex;
align-items: center;
justify-content: space-between;
}
​.nav-top h2 {
font-size: 24px;
font-weight: 700;
}
​.nav-top p {
font-size: 13px;
color: #8ea3b8;
margin-top: 2px;
}
​.nav-body {
flex: 1;
display: grid;
grid-template-columns: 1.65fr 1fr;
gap: 18px;
min-height: 0;
}
​.map-canvas {
position: relative;
border-radius: 18px;
overflow: hidden;
background: #142232;
border: 1px solid rgba(255, 255, 255, 0.08);
background-image:
linear-gradient(rgba(255, 255, 255, 0.045) 1px, transparent 1px),
linear-gradient(90deg, rgba(255, 255, 255, 0.045) 1px, transparent 1px);
background-size: 44px 44px;
}
​.map-road-h {
position: absolute;
left: 0;
right: 0;
top: 54%;
height: 12px;
background: rgba(148, 163, 184, 0.22);
transform: rotate(-6deg);
}
​.map-road-v {
position: absolute;
top: 0;
bottom: 0;
left: 46%;
width: 12px;
background: rgba(148, 163, 184, 0.22);
transform: rotate(10deg);
}
​.map-route {
position: absolute;
left: 18%;
top: 66%;
width: 58%;
height: 7px;
border-radius: 999px;
background: #3b82f6;
transform: rotate(-24deg);
box-shadow: 0 0 18px rgba(59, 130, 246, 0.8);
}
​.map-origin {
position: absolute;
left: 17%;
top: 64%;
width: 16px;
height: 16px;
border-radius: 50%;
background: #22c55e;
border: 3px solid #ffffff;
box-shadow: 0 0 12px rgba(34, 197, 94, 0.75);
}
​.map-destination {
position: absolute;
right: 21%;
top: 32%;
background: #ef4444;
color: #ffffff;
padding: 7px 14px;
border-radius: 999px;
font-size: 12px;
font-weight: 700;
box-shadow: 0 8px 20px rgba(239, 68, 68, 0.45);
}
​.nav-panel-col {
display: flex;
flex-direction: column;
gap: 14px;
}
​.nav-box {
background: #121c29;
border: 1px solid rgba(255, 255, 255, 0.08);
border-radius: 16px;
padding: 18px;
}
​.nav-box-title {
font-size: 12px;
text-transform: uppercase;
letter-spacing: 1px;
color: #8fa4b8;
margin-bottom: 8px;
font-weight: 700;
}
​.nav-box-value {
font-size: 24px;
font-weight: 700;
color: #ffffff;
}
​.nav-box-sub {
font-size: 13px;
color: #9fb2c4;
margin-top: 6px;
}
​.dest-input {
width: 100%;
margin-top: 12px;
padding: 11px 14px;
border-radius: 11px;
border: 1px solid rgba(255, 255, 255, 0.14);
background: #0a1018;
color: #ffffff;
font-size: 14px;
outline: none;
}
​.dest-input:focus {
border-color: #3b82f6;
}
​.preset-row {
display: flex;
gap: 8px;
margin-top: 10px;
flex-wrap: wrap;
}
​.preset-chip {
border: 1px solid rgba(255, 255, 255, 0.12);
background: #1a2738;
color: #e2e8f0;
padding: 6px 11px;
border-radius: 999px;
font-size: 12px;
cursor: pointer;
}
​.preset-chip:hover {
background: #24364d;
}
​@media (max-width: 768px) {
.hud-top {
flex-direction: column;
gap: 12px;
padding: 16px;
}
​.vehicle-meta .model {
font-size: 26px;
}
​.telemetry-grid {
grid-template-columns: repeat(2, 1fr);
gap: 10px;
left: 14px;
right: 14px;
bottom: 14px;
}
​.car-anchor {
bottom: 168px;
}
​.car-svg {
width: 215px;
}
​.nav-body {
grid-template-columns: 1fr;
}
}
</style>
</head>
<body>
<div class="app-viewport">
<!-- SAYFA 1: ANA SÜRÜŞ EKRANI -->
<section class="page active" id="page-home">
<div class="sky-fog">
<div class="city-horizon" id="cityHorizon"></div>
<div class="fog-band"></div>
</div>
​<div class="terrain-left"></div>
<div class="terrain-right"></div>
​<div class="road-stage">
<div class="asphalt"></div>
<div class="edge-line left"></div>
<div class="edge-line right"></div>
<div class="center-divider"></div>
<div class="dash-column left" id="leftDashColumn"></div>
<div class="dash-column right" id="rightDashColumn"></div>
</div>
​<header class="hud-top">
<div class="vehicle-meta">
<div class="eyebrow">ARABAM</div>
<div class="model" id="modelText">Fiat Linea 2012</div>
<div class="details" id="detailsText">16 ALJ 169 • Beyaz</div>
</div>
​<div class="action-bar">
<button class="hud-btn btn-edit" id="editBtn">Düzenle</button>
<button class="hud-btn btn-test" id="testBtn">Test Menüsü</button>
<button class="hud-btn btn-reset" id="resetBtn">Sıfırla</button>
<button class="hud-btn btn-nav-page" id="toNavBtn">Navigasyon (2. Sayfa) →</button>
</div>
</header>
​<div class="speed-badge" id="speedDisplay">0 km/h</div>
​<div class="car-anchor">
<svg class="car-svg" viewBox="0 0 280 165" xmlns="http://www.w3.org/2000/svg">
<!-- Yan aynalar -->
<rect x="47" y="65" width="17" height="11" rx="4" fill="#d7dee4" stroke="#96a2ad" stroke-width="1.6" />
<rect x="216" y="65" width="17" height="11" rx="4" fill="#d7dee4" stroke="#96a2ad" stroke-width="1.6" />
​<!-- Ana kasa -->
<path d="M66 44 C70 29, 98 22, 140 22 C182 22, 210 29, 214 44 L222 119 C222 128, 214 135, 201 136 L79 136 C66 135, 58 128, 58 119 Z"
fill="#f2f5f7" stroke="#c2cbd3" stroke-width="2" />
​<!-- Arka cam -->
<path d="M83 46 C90 35, 112 32, 140 32 C168 32, 190 35, 197 46 L190 70 C170 68, 110 68, 90 70 Z"
fill="#252f38" stroke="#687480" stroke-width="1.5" />
​<!-- Tavan parlaklığı ve tavan anteni -->
<rect x="88" y="35" width="104" height="10" rx="5" fill="#ffffff" opacity="0.72" />
<line x1="140" y1="22" x2="142" y2="4" stroke="#1c2329" stroke-width="2.6" stroke-linecap="round" />
​<!-- Bagaj ve FIAT logosu -->
<path d="M81 75 L199 75 L203 112 L77 112 Z" fill="#eef2f5" stroke="#cdd5dc" stroke-width="1.5" />
<circle cx="140" cy="87" r="7.5" fill="#dce3e8" stroke="#96a2ad" stroke-width="1.2" />
<text x="140" y="90" text-anchor="middle" font-size="7.2" font-weight="700" fill="#46525c">FIAT</text>
​<!-- Sol ve sağ arka stop lambaları -->
<path d="M65 81 C77 81, 86 84, 88 92 L86 103 C77 104, 67 102, 63 96 Z" fill="#c92a2a" stroke="#7c1515" stroke-width="1.2" />
<path d="M215 81 C203 81, 194 84, 192 92 L194 103 C203 104, 213 102, 217 96 Z" fill="#c92a2a" stroke="#7c1515" stroke-width="1.2" />
​<!-- Plaka -->
<rect x="104" y="115" width="72" height="16" rx="3" fill="#ffffff" stroke="#334155" stroke-width="1.2" />
<rect x="104" y="115" width="11" height="16" rx="2" fill="#1d4ed8" />
<text x="109.5" y="125.5" text-anchor="middle" font-size="7" font-weight="700" fill="#ffffff">TR</text>
<text x="144" y="126" text-anchor="middle" font-size="9" font-weight="700" fill="#0f172a" id="plateLabel">16 ALJ 169</text>
​<!-- Alt tampon -->
<rect x="83" y="133" width="114" height="5" rx="2.5" fill="#1e293b" />
</svg>
<div class="ground-shadow"></div>
</div>
​<footer class="telemetry-grid">
<div class="telemetry-box">
<div class="telemetry-val" id="tripValue">0,0 km</div>
<div class="telemetry-lbl">YOLCULUK</div>
</div>
<div class="telemetry-box">
<div class="telemetry-val" id="durationValue">0 min</div>
<div class="telemetry-lbl">SÜRE</div>
</div>
<div class="telemetry-box">
<div class="telemetry-val" id="maxSpeedValue">4 km/h</div>
<div class="telemetry-lbl">EN YÜKSEK HIZ</div>
</div>
<div class="telemetry-box">
<div class="telemetry-val" id="totalValue">0,0 km</div>
<div class="telemetry-lbl">TOPLAM</div>
</div>
</footer>
</section>
​<!-- SAYFA 2: NAVİGASYON EKRANI -->
<section class="page hidden-right" id="page-navigation">
<div class="nav-top">
<div>
<h2>Navigasyon • 2. Sayfa</h2>
<p>Navigasyon ekranı 2. sayfaya taşındı</p>
</div>
<button class="hud-btn btn-edit" id="backHomeBtn">← 1. Sayfa (Araç Ekranı)</button>
</div>
​<div class="nav-body">
<div class="map-canvas">
<div class="map-road-h"></div>
<div class="map-road-v"></div>
<div class="map-route"></div>
<div class="map-origin" title="Mevcut Konum"></div>
<div class="map-destination" id="mapDestPin">Hedef: Şehir Merkezi</div>
</div>
​<div class="nav-panel-col">
<div class="nav-box">
<div class="nav-box-title">Aktif Rota</div>
<div class="nav-box-value" id="activeDestText">Şehir Merkezi</div>
<div class="nav-box-sub" id="routeSummaryText">Tahmini süre: 12 dk • Mesafe: 6,4 km</div>
​<input
type="text"
class="dest-input"
id="destSearchInput"
placeholder="Hedef konum yazın..."
/>
​<div class="preset-row">
<button class="preset-chip" data-dest="Şehir Merkezi">Şehir Merkezi</button>
<button class="preset-chip" data-dest="Otogar">Otogar</button>
<button class="preset-chip" data-dest="Sanayi Bölgesi">Sanayi Bölgesi</button>
</div>
</div>
​<div class="nav-box">
<div class="nav-box-title">Sonraki Talimat</div>
<div class="nav-box-value">350 m sonra düz devam edin</div>
<div class="nav-box-sub">Anlık hız: <span id="navLiveSpeed">0 km/h</span></div>
</div>
</div>
</div>
</section>
</div>
​<script>
(function () {
const pageHome = document.getElementById("page-home");
const pageNav = document.getElementById("page-navigation");
const toNavBtn = document.getElementById("toNavBtn");
const backHomeBtn = document.getElementById("backHomeBtn");
const editBtn = document.getElementById("editBtn");
const testBtn = document.getElementById("testBtn");
const resetBtn = document.getElementById("resetBtn");
​const modelText = document.getElementById("modelText");
const detailsText = document.getElementById("detailsText");
const plateLabel = document.getElementById("plateLabel");
const speedDisplay = document.getElementById("speedDisplay");
const navLiveSpeed = document.getElementById("navLiveSpeed");
​const tripValue = document.getElementById("tripValue");
const durationValue = document.getElementById("durationValue");
const maxSpeedValue = document.getElementById("maxSpeedValue");
const totalValue = document.getElementById("totalValue");
​const destSearchInput = document.getElementById("destSearchInput");
const activeDestText = document.getElementById("activeDestText");
const mapDestPin = document.getElementById("mapDestPin");
const routeSummaryText = document.getElementById("routeSummaryText");
​let currentSpeed = 0;
let maxSpeed = 4;
let tripKm = 0.0;
let totalKm = 0.0;
let elapsedMin = 0;
let testInterval = null;
let isTesting = false;
​function renderHorizonCity() {
const container = document.getElementById("cityHorizon");
const heights = [38, 62, 30, 82, 50, 94, 68, 44, 78, 56, 36, 60];
const widths = [28, 42, 24, 54, 34, 62, 46, 30, 56, 40, 26, 38];
container.innerHTML = heights
.map(
(h, idx) =>
<div class="bldg" style="height:${h}px;width:${widths[idx]}px"></div>
)
.join("");
}
​function renderRoadDashes() {
const heights = [6, 8, 11, 15, 20, 27, 36, 46];
const markup = heights
.map((h) => <span class="road-dash" style="height:${h}px"></span>)
.join("");
document.getElementById("leftDashColumn").innerHTML = markup;
document.getElementById("rightDashColumn").innerHTML = markup;
}
​function showNavigationPage() {
pageHome.classList.remove("active");
pageHome.classList.add("hidden-left");
pageNav.classList.remove("hidden-right");
pageNav.classList.add("active");
}
​function showHomePage() {
pageNav.classList.remove("active");
pageNav.classList.add("hidden-right");
pageHome.classList.remove("hidden-left");
pageHome.classList.add("active");
}
​function syncTelemetry() {
speedDisplay.textContent = ${currentSpeed} km/h;
navLiveSpeed.textContent = ${currentSpeed} km/h;
tripValue.textContent = ${tripKm.toFixed(1).replace(".", ",")} km;
totalValue.textContent = ${totalKm.toFixed(1).replace(".", ",")} km;
durationValue.textContent = ${elapsedMin} min;
maxSpeedValue.textContent = ${maxSpeed} km/h;
}
​function startTestDrive() {
if (isTesting) {
clearInterval(testInterval);
testInterval = null;
isTesting = false;
currentSpeed = 0;
syncTelemetry();
return;
}
​isTesting = true;
let ticks = 0;
testInterval = setInterval(() => {
ticks += 1;
currentSpeed = Math.floor(Math.random() * 58) + 4;
if (currentSpeed > maxSpeed) {
maxSpeed = currentSpeed;
}
tripKm += currentSpeed / 3600;
totalKm += currentSpeed / 3600;
if (ticks % 20 === 0) {
elapsedMin += 1;
}
syncTelemetry();
}, 600);
}
​function resetAll() {
if (testInterval) {
clearInterval(testInterval);
testInterval = null;
}
isTesting = false;
currentSpeed = 0;
maxSpeed = 4;
tripKm = 0.0;
totalKm = 0.0;
elapsedMin = 0;
syncTelemetry();
}
​function editVehicle() {
const nextModel = prompt("Araç modelini girin:", modelText.textContent);
if (nextModel && nextModel.trim()) {
modelText.textContent = nextModel.trim();
}
​const nextDetails = prompt("Plaka ve renk bilgisini girin:", detailsText.textContent);
if (nextDetails && nextDetails.trim()) {
detailsText.textContent = nextDetails.trim();
const plateMatch = nextDetails.trim().match(/\d{2}\s*[A-ZÇĞİÖŞÜ]{1,3}\s*\d{2,4}/i);
if (plateMatch) {
plateLabel.textContent = plateMatch[0].toUpperCase();
}
}
}
​function setDestination(name) {
const clean = (name || "").trim() || "Şehir Merkezi";
activeDestText.textContent = clean;
mapDestPin.textContent = Hedef: ${clean};
const approxKm = (3.5 + (clean.length * 0.65)).toFixed(1).replace(".", ",");
const approxMin = Math.max(5, Math.round(clean.length * 1.4 + 6));
routeSummaryText.textContent = Tahmini süre: ${approxMin} dk • Mesafe: ${approxKm} km;
}
​toNavBtn.addEventListener("click", showNavigationPage);
backHomeBtn.addEventListener("click", showHomePage);
editBtn.addEventListener("click", editVehicle);
testBtn.addEventListener("click", startTestDrive);
resetBtn.addEventListener("click", resetAll);
​destSearchInput.addEventListener("input", (e) => {
setDestination(e.target.value);
});
​document.querySelectorAll(".preset-chip").forEach((chip) => {
chip.addEventListener("click", () => {
const dest = chip.getAttribute("data-dest");
destSearchInput.value = dest;
setDestination(dest);
});
});
​renderHorizonCity();
renderRoadDashes();
syncTelemetry();
})();
</script>
</body>
</html>
