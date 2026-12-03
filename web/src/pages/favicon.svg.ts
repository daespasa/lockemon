import { faviconSvg } from "../lib/pixels";

export const GET = () => new Response(faviconSvg, { headers: { "Content-Type": "image/svg+xml" } });
