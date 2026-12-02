// Server-side client of the Neraca Lab backend. Only imported by Server Components and Route
// Handlers, so the backend URL and the session token never reach the browser and the backend needs
// no CORS configuration. Every call sends the session token of the httpOnly cookie as
// `Authorization: Bearer <token>`; the backend checks login and permissions on every API.
import { cache } from "react"
import { cookies } from "next/headers"
import { redirect } from "next/navigation"

import { SESSION_COOKIE } from "@/lib/session-cookie"
import type { CompanyProfile, ProfileStatus } from "@/lib/company-profile"
import type { MacroDataSeriesChart, MacroDataSeriesList, MacroOutlook } from "@/lib/macro"
import type { MacroAnalysisOptions, MacroAnalysisPage, MacroAnalysisReport } from "@/lib/macro-analysis"
import type { ExcelStatus, MovementPage, OwnershipOptions, OwnershipReportPage } from "@/lib/ownership"
import type { OnePercentOptions, OnePercentPage, OnePercentReportPage } from "@/lib/ownership-one-percent"
import type { InsiderPage, RegistrationOptions } from "@/lib/registration"
import type { Portfolio } from "@/lib/portfolio"
import type {
  AnalysisOptions as PortfolioAnalysisOptions,
  AnalysisReport as PortfolioAnalysisReport,
  AnalysisRun as PortfolioAnalysisRun,
} from "@/lib/portfolio-analysis"
import { performanceQuery, type Performance } from "@/lib/portfolio-performance"
import type { HmmModel, HmmRunDetail, HmmRunList } from "@/lib/quant"
import type { Scorecards } from "@/lib/scorecards"
import type {
  TechnicalScreeningOptions,
  TechnicalScreeningReport,
  TechnicalScreeningRun,
  TechnicalSelectableCompanies,
} from "@/lib/technical-screening"
import type {
  AnalysisOptions,
  AnalysisPage,
  AnalysisReport,
  CompanyDetail,
  CompanyListResponse,
  Exchange,
  FundamentalsStatus,
  IngestionJobList,
  IngestionJobType,
  ListingPricesStatus,
  PermissionInfo,
  MacroRagDocumentPage,
  MacroStatus,
  MarketStatus,
  PriceQueue,
  PriceStatus,
  TechnicalMarket,
  RagDocumentPage,
  RagStatus,
  RagSourceType,
  Role,
  ScreeningOptions,
  ScreeningReport,
  ScreeningRun,
  ScreeningScope,
  SelectableCompanies,
  User,
} from "@/lib/types"

const API_URL = (process.env.NERACA_API_URL ?? "http://localhost:8080").replace(/\/+$/, "")

/** A failed backend call: HTTP status (0 = backend unreachable) and the ProblemDetail text. */
export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly title: string,
    readonly detail: string
  ) {
    super(`${title}: ${detail}`)
    this.name = "ApiError"
  }
}

function unreachable(): ApiError {
  return new ApiError(0, "Backend unreachable", `Cannot reach the Neraca Lab API at ${API_URL}. Is the backend running?`)
}

/** The session token of the request (httpOnly cookie), if any. */
export async function sessionToken(): Promise<string | undefined> {
  return (await cookies()).get(SESSION_COOKIE)?.value
}

async function authHeaders(): Promise<Record<string, string>> {
  const token = await sessionToken()
  return token ? { Authorization: `Bearer ${token}` } : {}
}

async function request(path: string): Promise<Response> {
  try {
    return await fetch(`${API_URL}${path}`, {
      cache: "no-store",
      headers: { Accept: "application/json", ...(await authHeaders()) },
    })
  } catch {
    throw unreachable()
  }
}

async function problem(path: string, response: Response): Promise<ApiError> {
  // Spring answers errors with an RFC 9457 ProblemDetail body
  let title = response.statusText || "Request failed"
  let detail = `${path} returned HTTP ${response.status}`
  try {
    const body = (await response.json()) as { title?: string; detail?: string }
    title = body.title ?? title
    detail = body.detail ?? detail
  } catch {
    // not JSON: keep the defaults
  }
  return new ApiError(response.status, title, detail)
}

/** GET for Server Components. A 401 (no / expired session) sends the browser to the login page. */
async function get<T>(path: string): Promise<T> {
  const response = await request(path)
  if (response.status === 401) {
    redirect("/login?expired=1")
  }
  if (!response.ok) {
    throw await problem(path, response)
  }
  return (await response.json()) as T
}

/**
 * GET /api/v1/auth/me: the logged-in user, or null without a valid session (no cookie, expired,
 * deactivated). Cached per request, so the layout and the page share one call.
 */
export const getCurrentUser = cache(async (): Promise<User | null> => {
  if (!(await sessionToken())) return null
  const response = await request("/api/v1/auth/me")
  if (response.status === 401) return null
  if (!response.ok) throw await problem("/api/v1/auth/me", response)
  return (await response.json()) as User
})

/** The logged-in user; without a valid session the browser goes to the login page. */
export async function requireUser(): Promise<User> {
  const user = await getCurrentUser()
  if (!user) redirect("/login?expired=1")
  return user
}

/** GET /api/v1/exchanges */
export const getExchanges = cache(() => get<Exchange[]>("/api/v1/exchanges"))

/** GET /api/v1/companies?exchange= */
export const getCompanies = cache((exchange: string) =>
  get<CompanyListResponse>(`/api/v1/companies?exchange=${encodeURIComponent(exchange)}`)
)

/** GET /api/v1/companies/{exchange}/{ticker}; cached per request so metadata and page share one call. */
export const getCompanyDetail = cache((exchange: string, ticker: string) =>
  get<CompanyDetail>(
    `/api/v1/companies/${encodeURIComponent(exchange)}/${encodeURIComponent(ticker)}`
  )
)

/** GET /api/v1/companies/{exchange}/{ticker}/profile (the Profile tab: IDX profile, dividends, payout ratios) */
export const getCompanyProfile = cache((exchange: string, ticker: string) =>
  get<CompanyProfile>(
    `/api/v1/companies/${encodeURIComponent(exchange)}/${encodeURIComponent(ticker)}/profile`
  )
)

/** GET /api/v1/companies/{exchange}/{ticker}/scorecards (the Fundamental (Score) tab: six rule-based agent scorecards) */
export const getCompanyScorecards = cache((exchange: string, ticker: string) =>
  get<Scorecards>(
    `/api/v1/companies/${encodeURIComponent(exchange)}/${encodeURIComponent(ticker)}/scorecards`
  )
)

/** GET /api/v1/portfolio (Portfolio > Position of the signed-in user) */
export const getPortfolio = cache(() => get<Portfolio>("/api/v1/portfolio"))

/** GET /api/v1/portfolio/analyses/options (Portfolio > Analysis: limits, the portfolio, companies with their scores) */
export const getPortfolioAnalysisOptions = cache(() =>
  get<PortfolioAnalysisOptions>("/api/v1/portfolio/analyses/options")
)

/** GET /api/v1/portfolio/analyses?limit= (the user's runs, most recent first) */
export const getPortfolioAnalyses = cache((limit: number) =>
  get<PortfolioAnalysisRun[]>(`/api/v1/portfolio/analyses?${new URLSearchParams({ limit: String(limit) })}`)
)

/** GET /api/v1/portfolio/analyses/{id} */
export const getPortfolioAnalysis = cache((id: string) =>
  get<PortfolioAnalysisReport>(`/api/v1/portfolio/analyses/${encodeURIComponent(id)}`)
)

/** GET /api/v1/portfolio/performance?range= (Portfolio > Performance) */
export const getPortfolioPerformance = cache((range: string) =>
  get<Performance>(`/api/v1/portfolio/performance${performanceQuery(range)}`)
)

/** GET /api/v1/quant/hmm/models (Quant > HMM: the models) */
export const getHmmModels = cache(() => get<HmmModel[]>("/api/v1/quant/hmm/models"))

/** GET /api/v1/quant/hmm/runs (Quant > HMM: the latest runs, without results) */
export const getHmmRuns = cache(() => get<HmmRunList>("/api/v1/quant/hmm/runs"))

/** GET /api/v1/quant/hmm/runs/{id} (one run and, once it succeeded, its result) */
export const getHmmRun = cache((id: string) =>
  get<HmmRunDetail>(`/api/v1/quant/hmm/runs/${encodeURIComponent(id)}`)
)

/** GET /api/v1/companies/profiles/status?exchange= (IDX company profiles card) */
export const getCompanyProfilesStatus = cache((exchange: string) =>
  get<ProfileStatus>(`/api/v1/companies/profiles/status?exchange=${encodeURIComponent(exchange)}`)
)

/** GET /api/v1/ingestions?type=&limit= (first page of the most recent jobs, without results) */
export const getIngestions = cache((type: IngestionJobType, limit: number) =>
  get<IngestionJobList>(`/api/v1/ingestions?type=${encodeURIComponent(type)}&limit=${limit}`)
)

/** GET /api/v1/prices/ingestions (the configured price provider and the queue length) */
export const getPriceQueue = cache(() => get<PriceQueue>("/api/v1/prices/ingestions"))

/** GET /api/v1/markets (the Forex pairs and commodities and how far their bars reach) */
export const getMarkets = cache(() => get<MarketStatus[]>("/api/v1/markets"))

/** GET /api/v1/macro/series (every macro series and its state) */
export const getMacroStatus = cache(() => get<MacroStatus>("/api/v1/macro/series"))

/** GET /api/v1/technical/markets (the exchanges and markets of the Technicals page) */
export const getTechnicalMarkets = cache(() => get<TechnicalMarket[]>("/api/v1/technical/markets"))

/** GET /api/v1/macro/analyses/options: the countries and indexes, macro agents, budget, models, stored data */
export const getMacroAnalysisOptions = cache(() => get<MacroAnalysisOptions>("/api/v1/macro/analyses/options"))

/** GET /api/v1/macro/analyses?limit=&offset= (one page, most recent first) */
export const getMacroAnalyses = cache((limit: number, offset: number) =>
  get<MacroAnalysisPage>(`/api/v1/macro/analyses?limit=${limit}&offset=${offset}`)
)

/** GET /api/v1/macro/analyses/{id}: the report */
export const getMacroAnalysis = cache((id: string) =>
  get<MacroAnalysisReport>(`/api/v1/macro/analyses/${encodeURIComponent(id)}`)
)

/** GET /api/v1/macro/outlook?country=&index=&range= (the Macro page) */
export const getMacroOutlook = cache((country: string, index: string | undefined, range: string) =>
  get<MacroOutlook>(
    `/api/v1/macro/outlook?${new URLSearchParams({ country, range, ...(index ? { index } : {}) })}`
  )
)

/** GET /api/v1/macro/data/series (Macro > Data: every series of Ingestion > Macro) */
export const getMacroDataSeries = cache(() => get<MacroDataSeriesList>("/api/v1/macro/data/series"))

/** GET /api/v1/macro/data/series/{code}?range= (Macro > Data: one series' chart) */
export const getMacroDataChart = cache((code: string, range: string) =>
  get<MacroDataSeriesChart>(
    `/api/v1/macro/data/series/${encodeURIComponent(code)}?${new URLSearchParams({ range })}`
  )
)

/** GET /api/v1/prices/status?exchange= (how far the stored prices and the index reach) */
export const getPriceStatus = cache((exchange: string) =>
  get<PriceStatus>(`/api/v1/prices/status?exchange=${encodeURIComponent(exchange)}`)
)

/** GET /api/v1/fundamentals/status?exchange= (screening data stored, active ETL run) */
export const getFundamentalsStatus = cache((exchange: string) =>
  get<FundamentalsStatus>(`/api/v1/fundamentals/status?exchange=${encodeURIComponent(exchange)}`)
)

/** GET /api/v1/listing-prices/status?exchange= (daily bars of the screening universe, active run) */
export const getListingPricesStatus = cache((exchange: string) =>
  get<ListingPricesStatus>(`/api/v1/listing-prices/status?exchange=${encodeURIComponent(exchange)}`)
)

/** GET /api/v1/rag/status (embedding model, news limits, stored counts) */
export const getRagStatus = cache(() => get<RagStatus>("/api/v1/rag/status"))

/** GET /api/v1/rag/documents?source=&limit= (most recently stored first) */
export const getRagDocuments = cache((source: RagSourceType, limit: number) =>
  get<RagDocumentPage>(`/api/v1/rag/documents?source=${source}&limit=${limit}`)
)

/** GET /api/v1/rag/macro/documents?country=&limit= (macro documents of a country, latest publication first) */
export const getRagMacroDocuments = cache((country: string, limit: number) =>
  get<MacroRagDocumentPage>(`/api/v1/rag/macro/documents?country=${encodeURIComponent(country)}&limit=${limit}`)
)

/** GET /api/v1/rag/xlsx/status (the exchanges and their Excel document types, the lists stored) */
export const getExcelStatus = cache(() => get<ExcelStatus>("/api/v1/rag/xlsx/status"))

/** GET /api/v1/rag/xlsx/reports?limit= (the stored ownership lists, latest day first; permission INGESTION) */
export const getExcelReports = cache((limit: number) =>
  get<OwnershipReportPage>(`/api/v1/rag/xlsx/reports?limit=${limit}`)
)

/** GET /api/v1/rag/xlsx/reports?documentType=OWNERSHIP_1_PERCENT&limit= (the stored monthly 1% lists) */
export const getOnePercentReports = cache((limit: number) =>
  get<OnePercentReportPage>(`/api/v1/rag/xlsx/reports?documentType=OWNERSHIP_1_PERCENT&limit=${limit}`)
)

/** GET /api/v1/ownership/one-percent/options (the latest monthly list and its highlights, the dates, the companies) */
export const getOnePercentOptions = cache(() => get<OnePercentOptions>("/api/v1/ownership/one-percent/options"))

/** GET /api/v1/ownership/one-percent?tickers&holder&transaction&status&group&from&to&sort&limit&offset */
export const getOnePercentMovements = cache((query: string) =>
  get<OnePercentPage>(`/api/v1/ownership/one-percent${query ? `?${query}` : ""}`)
)

/** GET /api/v1/ownership/options (the latest list and its largest movements, the dates, the companies) */
export const getOwnershipOptions = cache(() => get<OwnershipOptions>("/api/v1/ownership/options"))

/** GET /api/v1/ownership?tickers&holder&transaction&status&from&to&aliases&limit&offset */
export const getOwnershipMovements = cache((query: string) =>
  get<MovementPage>(`/api/v1/ownership${query ? `?${query}` : ""}`)
)

/** GET /api/v1/registrations/companies (the companies with registration reports, the filter options) */
export const getRegistrationOptions = cache(() => get<RegistrationOptions>("/api/v1/registrations/companies"))

/** GET /api/v1/registrations?tickers&transaction&role&from&to&limit&offset (directors' and commissioners' shares) */
export const getRegistrations = cache((query: string) =>
  get<InsiderPage>(`/api/v1/registrations${query ? `?${query}` : ""}`)
)

/** GET /api/v1/screenings/options */
export const getScreeningOptions = cache(() => get<ScreeningOptions>("/api/v1/screenings/options"))

/** GET /api/v1/screenings?limit=&scope= (most recent runs first; a tier's or selected stocks' screenings) */
export const getScreenings = cache((limit: number, scope: ScreeningScope) =>
  get<ScreeningRun[]>(`/api/v1/screenings?limit=${limit}&scope=${scope}`)
)

/** GET /api/v1/screenings/companies?exchange= (the companies that can be selected) */
export const getSelectableCompanies = cache((exchange: string) =>
  get<SelectableCompanies>(`/api/v1/screenings/companies?exchange=${encodeURIComponent(exchange)}`)
)

/** GET /api/v1/technical-screenings/options */
export const getTechnicalScreeningOptions = cache(() =>
  get<TechnicalScreeningOptions>("/api/v1/technical-screenings/options")
)

/** GET /api/v1/technical-screenings?limit=&scope= (most recent first; a tier's or selected stocks' runs) */
export const getTechnicalScreenings = cache((limit: number, scope: ScreeningScope) =>
  get<TechnicalScreeningRun[]>(`/api/v1/technical-screenings?limit=${limit}&scope=${scope}`)
)

/** GET /api/v1/technical-screenings/companies?exchange= (the companies that can be selected, with their prices) */
export const getTechnicalSelectableCompanies = cache((exchange: string) =>
  get<TechnicalSelectableCompanies>(`/api/v1/technical-screenings/companies?exchange=${encodeURIComponent(exchange)}`)
)

/** GET /api/v1/technical-screenings/{id}: the report */
export const getTechnicalScreening = cache((id: string) =>
  get<TechnicalScreeningReport>(`/api/v1/technical-screenings/${encodeURIComponent(id)}`)
)

/** GET /api/v1/analyses/options: the companies with their stored data, agents, budget, models */
export const getAnalysisOptions = cache(() => get<AnalysisOptions>("/api/v1/analyses/options"))

/** GET /api/v1/analyses?limit=&offset= (one page, most recent first) */
export const getAnalyses = cache((limit: number, offset: number) =>
  get<AnalysisPage>(`/api/v1/analyses?limit=${limit}&offset=${offset}`)
)

/** GET /api/v1/analyses/{id}: the report */
export const getAnalysis = cache((id: string) => get<AnalysisReport>(`/api/v1/analyses/${encodeURIComponent(id)}`))

/** GET /api/v1/screenings/{id}: the report */
export const getScreening = cache((id: string) =>
  get<ScreeningReport>(`/api/v1/screenings/${encodeURIComponent(id)}`)
)

/** GET /api/v1/admin/users */
export const getUsers = cache(() => get<User[]>("/api/v1/admin/users"))

/** GET /api/v1/admin/roles */
export const getRoles = cache(() => get<Role[]>("/api/v1/admin/roles"))

/** GET /api/v1/admin/permissions */
export const getPermissions = cache(() => get<PermissionInfo[]>("/api/v1/admin/permissions"))

// ---------------------------------------------------------------- Route Handlers

function unreachableResponse(): Response {
  const error = unreachable()
  return Response.json({ title: error.title, detail: error.detail, status: 503 }, { status: 503 })
}

/** Statuses whose response must not have a body. */
function bodyless(status: number): boolean {
  return status === 204 || status === 205 || status === 304
}

/**
 * Route Handlers: sends a request to the backend with the session token and returns its answer as
 * is (status, body, Content-Type), so the browser sees the backend's JSON or ProblemDetail. An
 * unreachable backend becomes a 503 ProblemDetail.
 */
export async function forward(path: string, init?: RequestInit): Promise<Response> {
  let response: Response
  try {
    response = await fetch(`${API_URL}${path}`, {
      ...init,
      cache: "no-store",
      headers: { Accept: "application/json", ...(await authHeaders()), ...init?.headers },
    })
  } catch {
    return unreachableResponse()
  }
  if (bodyless(response.status)) {
    return new Response(null, { status: response.status })
  }
  return new Response(await response.arrayBuffer(), {
    status: response.status,
    headers: { "Content-Type": response.headers.get("Content-Type") ?? "application/json" },
  })
}

/** Route Handlers: forwards the browser's request (method, body, Content-Type) to a backend path. */
export async function forwardRequest(request: Request, path: string): Promise<Response> {
  const hasBody = request.method !== "GET" && request.method !== "HEAD"
  const contentType = request.headers.get("Content-Type")
  return forward(path, {
    method: request.method,
    body: hasBody ? await request.arrayBuffer() : undefined,
    headers: hasBody && contentType ? { "Content-Type": contentType } : undefined,
  })
}

/** Response headers of a file download passed on to the browser. */
const FILE_HEADERS = [
  "Content-Type",
  "Content-Length",
  "Content-Disposition",
  "ETag",
  "X-Checksum-SHA256",
  "X-Content-Type-Options",
]

/**
 * Route Handlers: streams a file download (uploaded workbook, avatar) from the backend to the
 * browser with its headers (name, type, size, checksum). Errors are passed on as ProblemDetail JSON;
 * an unreachable backend becomes a 503 ProblemDetail.
 */
export async function forwardFile(path: string): Promise<Response> {
  let response: Response
  try {
    response = await fetch(`${API_URL}${path}`, {
      cache: "no-store",
      headers: { Accept: "*/*", ...(await authHeaders()) },
    })
  } catch {
    return unreachableResponse()
  }
  if (!response.ok) {
    return new Response(await response.arrayBuffer(), {
      status: response.status,
      headers: { "Content-Type": response.headers.get("Content-Type") ?? "application/json" },
    })
  }
  const headers = new Headers({ "Cache-Control": "private, no-store" })
  for (const name of FILE_HEADERS) {
    const value = response.headers.get(name)
    if (value) headers.set(name, value)
  }
  return new Response(response.body, { status: response.status, headers })
}

/** Backend login (no session yet). */
export async function backendLogin(body: string): Promise<Response> {
  try {
    return await fetch(`${API_URL}/api/v1/auth/login`, {
      method: "POST",
      cache: "no-store",
      headers: { Accept: "application/json", "Content-Type": "application/json" },
      body,
    })
  } catch {
    return unreachableResponse()
  }
}
