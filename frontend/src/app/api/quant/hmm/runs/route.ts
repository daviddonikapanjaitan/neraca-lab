import type { NextRequest } from "next/server"

import { forward, forwardRequest } from "@/lib/api"

/** GET /api/quant/hmm/runs?model= -> backend GET /api/v1/quant/hmm/runs (the latest runs, without results). */
export async function GET(request: NextRequest) {
  const model = request.nextUrl.searchParams.get("model")?.trim()
  const query = model && /^[A-Z0-9_]{1,40}$/i.test(model) ? `?${new URLSearchParams({ model })}` : ""
  return forward(`/api/v1/quant/hmm/runs${query}`)
}

/** POST /api/quant/hmm/runs {model, asset, basis, robustness} -> backend POST /api/v1/quant/hmm/runs (202, queued). */
export async function POST(request: Request) {
  return forwardRequest(request, "/api/v1/quant/hmm/runs")
}
