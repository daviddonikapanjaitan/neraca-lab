import { forward } from "@/lib/api"

/** GET /api/quant/hmm/models -> backend GET /api/v1/quant/hmm/models (the HMM models and their runs). */
export async function GET() {
  return forward("/api/v1/quant/hmm/models")
}
