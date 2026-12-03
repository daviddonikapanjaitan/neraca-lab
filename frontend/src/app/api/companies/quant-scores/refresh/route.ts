import { forward } from "@/lib/api"

/**
 * POST /api/companies/quant-scores/refresh?exchange= -> backend POST /api/v1/companies/quant-scores/refresh?exchange=
 * (the company list's "Refresh scores": computes every Fundamental Score again and stores the board).
 */
export async function POST(request: Request) {
  const exchange = new URL(request.url).searchParams.get("exchange")?.trim() || "IDX"
  return forward(`/api/v1/companies/quant-scores/refresh?exchange=${encodeURIComponent(exchange)}`, { method: "POST" })
}
