# URLs & Remote Paths

Everything link-like in the Femin content bundle, in one place.

## Files

| File | What it lists | Rows |
|---|---|---:|
| `all-urls.csv` | Every unique web URL cited in article or pregnancy-week references, with domain, citation counts and citing items | 862 |
| `urls-by-domain.md` | The same URLs grouped by domain, with per-domain counts | 862 |
| `remote-media-paths.csv` | Every remote storage path referenced by the app (article Markdown bodies in 9 languages, article images, story images, pregnancy images, yoga videos, AI image messages) | 3,020 |

## Reference URLs at a glance

- **1,487 citations** → **862 unique URLs** across **181 domains**.
- Article references: 1,139 citations (from 217 of 221 articles). Pregnancy week references: 348 citations (all 46 weeks).
- 28 URLs are cited by both articles and pregnancy weeks.

### Top domains

| Domain | Unique URLs | Citations |
|---|---:|---:|
| mayoclinic.org | 91 | 224 |
| acog.org | 60 | 170 |
| nhs.uk | 95 | 143 |
| my.clevelandclinic.org | 54 | 126 |
| marchofdimes.org | 29 | 76 |
| medlineplus.gov | 18 | 60 |
| pmc.ncbi.nlm.nih.gov | 37 | 57 |
| health.clevelandclinic.org | 26 | 41 |
| cdc.gov | 22 | 33 |
| hopkinsmedicine.org | 18 | 26 |
| newsnetwork.mayoclinic.org | 12 | 25 |
| healthychildren.org | 15 | 23 |

## Remote storage paths (not bundled, not verified)

The 3,020 remote paths (3,019 unique) point inside the app's storage layout under `storage/women_health/...`. `res/values/strings.xml` names the Firebase Storage bucket `femin-28607.appspot.com`, but these are relative object paths, not download URLs. The files were **not** downloadable from the public bucket URL patterns tried (HTTP 404), so they are recorded as paths only and nothing was fetched.

| Content type | Role | Rows |
|---|---|---:|
| AI Coach image message | Image message | 3 |
| Article | Article body (Markdown) | 1989 |
| Article | Main image | 221 |
| Article | Thumbnail image | 221 |
| Article story card | Story image | 441 |
| Pregnancy week card | Advice image | 46 |
| Pregnancy week card | Baby image | 46 |
| Pregnancy week card | Mom image | 46 |
| Pregnancy yoga video | Video | 7 |

Remote image references are also listed per owner in `07-Images/remote-content-images.csv`; article-week reference details are in `01-Articles/article-references.csv` and `02-Pregnancy/pregnancy-references.csv`.
