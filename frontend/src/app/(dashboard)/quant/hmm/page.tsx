import type { Metadata } from "next"

import { AccessDenied } from "@/components/access-denied"
import { ApiErrorState } from "@/components/api-error-state"
import { HmmHome } from "@/components/quant/hmm-home"
import { ApiError, getHmmModels, getHmmRuns, requireUser } from "@/lib/api"
import { hasPermission, homePath } from "@/lib/permissions"
import type { HmmModel, HmmRunList } from "@/lib/quant"

export const metadata: Metadata = {
  title: "Quant HMM",
}

async function load(): Promise<{ models: HmmModel[]; runs: HmmRunList } | ApiError> {
  try {
    const [models, runs] = await Promise.all([getHmmModels(), getHmmRuns()])
    return { models, runs }
  } catch (error) {
    if (error instanceof ApiError) return error
    throw error
  }
}

/**
 * Quant > HMM (instruction/INSTRUCTION.md): hidden Markov model regimes trained by the Java backend - the list of the
 * HMM models (today the El Nino / La Nina models of the research notebooks 9 and 10), training a model on IHSG, LQ45
 * or any IDX stock with stored prices, and the runs with their results. Research only: no score uses it. Permission
 * COMPANIES.
 */
export default async function Page() {
  const user = await requireUser()
  if (!hasPermission(user, "COMPANIES")) {
    return <AccessDenied permission="COMPANIES" homeHref={homePath(user)} />
  }
  const data = await load()
  if (data instanceof ApiError) {
    return (
      <div className="flex flex-1 flex-col items-center justify-center gap-4 p-4 pt-0">
        <ApiErrorState error={data} backHref={homePath(user)} backLabel="Back" />
      </div>
    )
  }
  return (
    <div className="flex min-w-0 flex-1 flex-col gap-4 p-4 pt-0">
      <HmmHome models={data.models} initialRuns={data.runs} />
    </div>
  )
}
