import type { Metadata } from "next"

import { AccessDenied } from "@/components/access-denied"
import { QuantLater } from "@/components/quant/quant-later"
import { requireUser } from "@/lib/api"
import { hasPermission, homePath } from "@/lib/permissions"

export const metadata: Metadata = {
  title: "Quant Backtest",
}

/** Quant > Backtest: planned (instruction/INSTRUCTION.md: "Backtest (Later)"). */
export default async function Page() {
  const user = await requireUser()
  if (!hasPermission(user, "COMPANIES")) {
    return <AccessDenied permission="COMPANIES" homeHref={homePath(user)} />
  }
  return (
    <div className="flex min-w-0 flex-1 flex-col gap-4 p-4 pt-0">
      <QuantLater title="Backtest" description="A backtest workbench for the quant rules (HMM regimes, technical and fundamental scores) against buy-and-hold and SMA 200. This page comes later." />
    </div>
  )
}
