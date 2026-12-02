import type { Metadata } from "next"

import { AccessDenied } from "@/components/access-denied"
import { QuantLater } from "@/components/quant/quant-later"
import { requireUser } from "@/lib/api"
import { hasPermission, homePath } from "@/lib/permissions"

export const metadata: Metadata = {
  title: "Quant GARCH",
}

/** Quant > GARCH: planned (instruction/INSTRUCTION.md: "GARCH (Later)"). */
export default async function Page() {
  const user = await requireUser()
  if (!hasPermission(user, "COMPANIES")) {
    return <AccessDenied permission="COMPANIES" homeHref={homePath(user)} />
  }
  return (
    <div className="flex min-w-0 flex-1 flex-col gap-4 p-4 pt-0">
      <QuantLater title="GARCH" description="Volatility models (GARCH) of IHSG, LQ45 and IDX stocks: conditional volatility, volatility regimes and risk sizing. This page comes later." />
    </div>
  )
}
