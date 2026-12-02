"use client"

import { Fragment } from "react"
import Link from "next/link"
import { usePathname } from "next/navigation"

import {
  Breadcrumb,
  BreadcrumbItem,
  BreadcrumbLink,
  BreadcrumbList,
  BreadcrumbPage,
  BreadcrumbSeparator,
} from "@/components/ui/breadcrumb"
import {
  OWNERSHIP_HREF,
  OWNERSHIP_ONE_PERCENT_HREF,
  REGISTRATION_HREF,
  TECHNICALS_HREF,
} from "@/lib/companies-sections"
import { INGESTION_HOME, INGESTION_SECTIONS } from "@/lib/ingestion-sections"
import { MACRO_ANALYSIS_HREF, MACRO_DATA_HREF, MACRO_HREF } from "@/lib/macro"
import { PORTFOLIO_ANALYSIS_HREF, PORTFOLIO_HREF, PORTFOLIO_PERFORMANCE_HREF } from "@/lib/portfolio"
import { QUANT_HMM_HREF, QUANT_SECTIONS } from "@/lib/quant"
import {
  ANALYSIS_HREF,
  SELECTED_STOCKS_HREF,
  TECHNICALS_ALL_HREF,
  TECHNICALS_SELECTED_HREF,
} from "@/lib/screening-sections"

interface Crumb {
  label: string
  href: string
}

const ADMIN_PAGES: Record<string, string> = {
  users: "User Management",
  roles: "Role Management",
}

/**
 * /companies                -> Companies
 * /companies/technicals     -> Companies / Technicals
 * /companies/ownership      -> Companies / Ownership (>=5%)
 * /companies/ownership-one-percent -> Companies / Ownership (>=1%)
 * /companies/IDX/HRTA       -> Companies / IDX / HRTA
 * /admin/users              -> Admin Center / User Management
 * /ingestion/prices         -> Ingestion / Price Ingestion
 * /screening                -> Screening / Fundamental (All)
 * /screening/<id>           -> Screening / Fundamental (All) / Report
 * /screening/selected/<id>  -> Screening / Fundamental (Selected) / Report
 * /screening/technicals/<id>          -> Screening / Technicals (All) / Report
 * /screening/technicals/selected/<id> -> Screening / Technicals (Selected) / Report
 * /screening/analysis/<id>  -> Screening / Analysis / Report
 * /portfolio                -> Portfolio / Position
 * /portfolio/performance    -> Portfolio / Performance
 * /portfolio/analysis/<id>  -> Portfolio / Analysis / Report
 * /macro                    -> Macro / Outlook
 * /macro/data               -> Macro / Data
 * /macro/analysis/<id>      -> Macro / AI Analysis / Report
 * /quant/hmm                -> Quant / HMM
 * /quant/hmm/<id>           -> Quant / HMM / Run
 * The exchange crumb opens the company list filtered by that exchange.
 */
function crumbs(pathname: string): Crumb[] {
  const segments = pathname.split("/").filter(Boolean).map((s) => decodeURIComponent(s))
  if (segments[0] === "admin") {
    const page = ADMIN_PAGES[segments[1] ?? ""]
    return page
      ? [{ label: "Admin Center", href: "/admin/users" }, { label: page, href: pathname }]
      : [{ label: "Admin Center", href: "/admin/users" }]
  }
  if (segments[0] === "ingestion") {
    const page = INGESTION_SECTIONS.find((s) => s.href === `/ingestion/${segments[1] ?? ""}`)
    return page
      ? [{ label: "Ingestion", href: INGESTION_HOME }, { label: page.title, href: page.href }]
      : [{ label: "Ingestion", href: INGESTION_HOME }]
  }
  if (segments[0] === "screening") {
    const technicalsSelected = segments[1] === "technicals" && segments[2] === "selected"
    const section =
      segments[1] === "analysis"
        ? { label: "Analysis", href: ANALYSIS_HREF }
        : segments[1] === "selected"
          ? { label: "Fundamental (Selected)", href: SELECTED_STOCKS_HREF }
          : technicalsSelected
            ? { label: "Technicals (Selected)", href: TECHNICALS_SELECTED_HREF }
            : segments[1] === "technicals"
              ? { label: "Technicals (All)", href: TECHNICALS_ALL_HREF }
              : { label: "Fundamental (All)", href: "/screening" }
    // the segments of the page itself: /screening, /screening/selected, /screening/technicals/selected, ...
    const depth = technicalsSelected ? 3 : segments[1] === "analysis" || segments[1] === "selected" || segments[1] === "technicals" ? 2 : 1
    const report = segments.length > depth
    return [
      { label: "Screening", href: "/screening" },
      section,
      ...(report ? [{ label: "Report", href: pathname }] : []),
    ]
  }
  if (segments[0] === "portfolio") {
    if (segments[1] === "analysis") {
      const crumbs: Crumb[] = [
        { label: "Portfolio", href: PORTFOLIO_HREF },
        { label: "Analysis", href: PORTFOLIO_ANALYSIS_HREF },
      ]
      if (segments[2]) crumbs.push({ label: "Report", href: pathname })
      return crumbs
    }
    return [
      { label: "Portfolio", href: PORTFOLIO_HREF },
      segments[1] === "performance"
        ? { label: "Performance", href: PORTFOLIO_PERFORMANCE_HREF }
        : { label: "Position", href: PORTFOLIO_HREF },
    ]
  }
  if (segments[0] === "quant") {
    const section = QUANT_SECTIONS.find((s) => s.href === `/quant/${segments[1] ?? ""}`) ?? QUANT_SECTIONS[0]
    return [
      { label: "Quant", href: QUANT_HMM_HREF },
      { label: section.title, href: section.href },
      ...(segments[1] === "hmm" && segments.length > 2 ? [{ label: "Run", href: pathname }] : []),
    ]
  }
  if (segments[0] === "macro") {
    const analysis = segments[1] === "analysis"
    const section = analysis
      ? { label: "AI Analysis", href: MACRO_ANALYSIS_HREF }
      : segments[1] === "data"
        ? { label: "Data", href: MACRO_DATA_HREF }
        : { label: "Outlook", href: MACRO_HREF }
    return [
      { label: "Macro", href: MACRO_HREF },
      section,
      ...(analysis && segments.length > 2 ? [{ label: "Report", href: pathname }] : []),
    ]
  }
  if (segments[0] !== "companies") {
    return segments.map((s, i) => ({
      label: s.charAt(0).toUpperCase() + s.slice(1),
      href: "/" + segments.slice(0, i + 1).join("/"),
    }))
  }
  const result: Crumb[] = [{ label: "Companies", href: "/companies" }]
  if (segments[1] === "technicals") {
    return [...result, { label: "Technicals", href: TECHNICALS_HREF }]
  }
  if (segments[1] === "registration") {
    return [...result, { label: "Registration", href: REGISTRATION_HREF }]
  }
  if (segments[1] === "ownership") {
    return [...result, { label: "Ownership (>=5%)", href: OWNERSHIP_HREF }]
  }
  if (segments[1] === "ownership-one-percent") {
    return [...result, { label: "Ownership (>=1%)", href: OWNERSHIP_ONE_PERCENT_HREF }]
  }
  const [, exchange, ticker] = segments
  if (exchange) {
    const code = exchange.toUpperCase()
    result.push({ label: code, href: `/companies?exchange=${encodeURIComponent(code)}` })
  }
  if (ticker) {
    result.push({ label: ticker.toUpperCase(), href: pathname })
  }
  return result
}

export function DynamicBreadcrumb() {
  const pathname = usePathname()
  const items = crumbs(pathname)

  if (items.length === 0) return null

  return (
    <Breadcrumb>
      <BreadcrumbList>
        {items.map((item, index) => {
          const isLast = index === items.length - 1
          // the first crumb (and its separator) is hidden on mobile when there are more
          const hideOnMobile = index === 0 && items.length > 1
          return (
            // item and separator are sibling <li>s (an <li> inside an <li> breaks hydration)
            <Fragment key={item.href + index}>
              <BreadcrumbItem className={hideOnMobile ? "hidden md:inline-flex" : undefined}>
                {isLast ? (
                  <BreadcrumbPage>{item.label}</BreadcrumbPage>
                ) : (
                  <BreadcrumbLink render={<Link href={item.href} />}>{item.label}</BreadcrumbLink>
                )}
              </BreadcrumbItem>
              {!isLast && <BreadcrumbSeparator className={hideOnMobile ? "hidden md:block" : undefined} />}
            </Fragment>
          )
        })}
      </BreadcrumbList>
    </Breadcrumb>
  )
}
