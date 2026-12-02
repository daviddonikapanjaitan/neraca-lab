import Link from "next/link"
import { ClockIcon } from "lucide-react"

import { buttonVariants } from "@/components/ui/button"
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card"
import { QUANT_HMM_HREF } from "@/lib/quant"

/** A Quant page that is planned but not built yet (GARCH, Backtest). */
export function QuantLater({ title, description }: { title: string; description: string }) {
  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex items-center gap-2">
          <ClockIcon className="size-4 text-muted-foreground" />
          {title}
        </CardTitle>
        <CardDescription>Coming later</CardDescription>
      </CardHeader>
      <CardContent className="flex flex-col items-start gap-3 text-sm text-muted-foreground">
        <p>{description}</p>
        <Link href={QUANT_HMM_HREF} className={buttonVariants({ variant: "outline", size: "sm" })}>
          Open HMM
        </Link>
      </CardContent>
    </Card>
  )
}
