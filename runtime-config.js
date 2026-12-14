// Runtime configuration injected at deploy time (keeps API keys out of source control).
// When deployed via GitHub Actions with secrets.API_SPORTS_KEY configured, that key is injected here.
window.__AETHER_API_SPORTS_KEY__ = window.__AETHER_API_SPORTS_KEY__ || '';
