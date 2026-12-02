import type { NextRequest } from "next/server"

import { forward } from "@/lib/api"

/** GET /api/quant/hmm/assets?query= -> backend GET /api/v1/quant/hmm/assets (IHSG, LQ45 and stocks with prices). */
export async function GET(request: NextRequest) {
  const query = (request.nextUrl.searchParams.get("query") ?? "").trim().slice(0, 40)
  return forward(`/api/v1/quant/hmm/assets?${new URLSearchParams({ query })}`)
}
