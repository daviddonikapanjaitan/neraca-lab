import { redirect } from "next/navigation"

import { QUANT_HMM_HREF } from "@/lib/quant"

/** Quant opens its first page, HMM. */
export default function Page() {
  redirect(QUANT_HMM_HREF)
}
