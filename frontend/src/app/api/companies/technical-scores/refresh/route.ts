import { forward } from "@/lib/api"

/**
 * POST /api/companies/technical-scores/refresh?exchange= -> backend POST
 * /api/v1/companies/technical-scores/refresh?exchange= (the company list's "Refresh scores": computes every Technical
 * Score again and stores the board; 15 - 40 seconds).
 */
export async function POST(request: Request) {
  const exchange = new URL(request.url).searchParams.get("exchange")?.trim() || "IDX"
  return forward(`/api/v1/companies/technical-scores/refresh?exchange=${encodeURIComponent(exchange)}`, {
    method: "POST",
  })
}
