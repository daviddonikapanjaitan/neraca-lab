import type { Metadata } from "next"
import { notFound } from "next/navigation"

import { AccessDenied } from "@/components/access-denied"
import { ApiErrorState } from "@/components/api-error-state"
import { HmmReport } from "@/components/quant/hmm-report"
import { ApiError, getHmmRun, requireUser } from "@/lib/api"
import { isJobId } from "@/lib/ingestion"
import { hasPermission, homePath } from "@/lib/permissions"
import { QUANT_HMM_HREF, type HmmRunDetail } from "@/lib/quant"

export const metadata: Metadata = {
  title: "HMM Run",
}

async function load(id: string): Promise<HmmRunDetail | ApiError> {
  try {
    return await getHmmRun(id)
  } catch (error) {
    if (error instanceof ApiError) return error
    throw error
  }
}

/** Quant > HMM > one run: its progress, then the model summary, backtest, regimes, robustness, distributions, Q-Q and tail risk. */
export default async function Page({ params }: { params: Promise<{ id: string }> }) {
  const user = await requireUser()
  if (!hasPermission(user, "COMPANIES")) {
    return <AccessDenied permission="COMPANIES" homeHref={homePath(user)} />
  }
  const { id } = await params
  if (!isJobId(id)) notFound()
  const data = await load(id)
  if (data instanceof ApiError) {
    if (data.status === 404) notFound()
    return (
      <div className="flex flex-1 flex-col items-center justify-center gap-4 p-4 pt-0">
        <ApiErrorState error={data} backHref={QUANT_HMM_HREF} backLabel="Back to HMM" />
      </div>
    )
  }
  return (
    <div className="flex min-w-0 flex-1 flex-col gap-4 p-4 pt-0">
      <HmmReport initial={data} />
    </div>
  )
}
