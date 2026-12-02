import { forward } from "@/lib/api"
import { isJobId } from "@/lib/ingestion"

type Params = { params: Promise<{ id: string }> }

function notFound(): Response {
  return Response.json(
    { title: "Run not found", status: 404, detail: "No such HMM run" },
    { status: 404, headers: { "Content-Type": "application/problem+json" } }
  )
}

/** GET /api/quant/hmm/runs/{id} -> backend GET /api/v1/quant/hmm/runs/{id} (the run and, once done, its result). */
export async function GET(_request: Request, { params }: Params) {
  const { id } = await params
  if (!isJobId(id)) return notFound()
  return forward(`/api/v1/quant/hmm/runs/${encodeURIComponent(id)}`)
}

/** DELETE /api/quant/hmm/runs/{id} -> backend DELETE /api/v1/quant/hmm/runs/{id} (a finished run). */
export async function DELETE(_request: Request, { params }: Params) {
  const { id } = await params
  if (!isJobId(id)) return notFound()
  return forward(`/api/v1/quant/hmm/runs/${encodeURIComponent(id)}`, { method: "DELETE" })
}
