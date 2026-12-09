# 4. Stratum Planner

Manage weight-scale sampling: sampling plans, populations, strata and the
default species/grade ratios used to convert weight to volume. Available to
ministry and forest-industry users. Changes need the Sample Plan
Administrator role (ministry, or industry for your own populations).

## Screens

| Menu item | Use it to |
|---|---|
| **Sampling Plans** | Find plans by population, sampling year, dates, status, location, district or owner. |
| **Add Sampling Plan** | Create a new plan. You can also create the population if it doesn't exist yet. |
| **Populations** | Find populations by population, year or owner. |
| **Strata** | List the strata in a population and year. |
| **Population Species / Grades** | Statistics for a population. Drill down to a stratum and to a single sample. |

![Search For Sampling Plans](images/04-sampling-plans.png)

## Common tasks

### Take a sampling plan through approval

1. Open the plan from **Sampling Plans**.
2. Add strata with **Add Stratum**. Open a stratum to edit it, set its
   **Estimates**, and add default ratios with **Add Default Ratio**.
3. Select **Propose** when the plan is ready.
4. An administrator selects **Approve** or **Reject**.

Other plan actions:
- **Copy** starts a new plan from this one.
- **Create New Plan From Actuals** starts one from the samples actually taken.
- **Delete** removes the plan.

Use **Print Sample Plan Report** or **Print Stratum Description Report** for
paper copies.

### Read the totals and charts

The lists end with a totals row, as the old system's pages did:

- **Strata** and **Population Species / Grades**: **Population Totals**, the
  population's own loads, volume, weight, ratio, load size, billed figures and
  precision. On the species, grade and segregation lists the population's
  weight appears under **Fraction**, marked *Weight*.
- A stratum's species, grades and segregations: **Stratum Totals**.
- A single sample's species, grades and segregations: **Sample Totals**, the
  sample's volume and weight and the sum of the ratios.
- A sampling plan's **Stratum Plans** and **Sampling Plan Comparison** tabs:
  **Population Totals** and **Population Stats** (load size, precision and
  sampling frequency).
- A stratum plan's **Default Ratios**: **Totals**, the sum of the ratios.

The species and grade lists show a **Species Profile** or **Grade Profile**
bar chart of each one's share of the volume. A stratum's **Samples** tab charts
**Sample Ratio versus Scale Date** and **Sample Volume versus Sample Weight**,
each with the stratum's mean and the ±2 standard deviation lines, and its
**Sample Loads by Scale Month** tab charts the loads per month. Ratios show five
decimals and precision and fractions are percentages.

![Population Species / Grades: the Population Totals row and the Species Profile chart](images/04-population-species.png)
