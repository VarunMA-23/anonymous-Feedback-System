const PROD_API = "https://anon-feedback.onrender.com";

export const API_BASE =
  ["localhost", "127.0.0.1"].includes(location.hostname) ? "http://localhost:8080" : PROD_API;
