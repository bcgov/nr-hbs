# 2. Queries

Look up invoices, statements, transmissions, harvest history and timber mark
information. Available to ministry and forest-industry users. Industry users
only see documents and history for their own organization.

## Screens

| Menu item | Use it to |
|---|---|
| **Billing History (By Date of Invoice)** | Report billed volumes and values by month for a date range, filtered by district, mark holder, management unit, forest file, timber mark, species, product, grade or billing type. Download as **PDF** or **CSV**. |
| **Scaling History (By Date of Scale)** | The same, for scaled volumes, with region/district scaled and scale site filters. Download as **PDF**. |
| **Single Invoice / Statement** | Open one invoice or statement by its statement number. |
| **Multiple Invoices / Statements** | Find invoices and statements by document type, number, scale or issue dates, timber mark, scale site, population, stratum, district or client (original, copy-to or both). Print the list or a client register. |
| **Transmission Records for Invoices and Statements** | See which statements were transmitted to a client, and when, between two dates. |
| **List of Invoices and Volume Statements** | Run the piece-scale or weight-scale billing summary report. You must give at least one of region/district of harvest, file type, management unit type, forest file ID or timber mark, **and** either region/district of scale or scale site. |
| **Scale Site Summary** | Summarize returns for scale sites or marks, grouped as you choose. |
| **Aged Unbilled Scale** | *Ministry only.* Find scale that has not been billed, by scale method, scaled before a date. |
| **Cut to Cruise Comparison** | Compare cut volumes with cruise volumes. Give a timber mark, forest file ID, client, or client and location. |
| **Timber Mark Information** | Look up a timber mark and open its details. |

![Billing History (By Date of Invoice) criteria](images/02-billing-history.png)

## Common tasks

### Get a copy of an invoice or statement

1. **Queries › Single Invoice / Statement**.
2. Enter the **Statement Number** and select **Search**.
3. Use the download button in the result row to save the PDF.

If you don't know the number, use **Multiple Invoices / Statements** with a
timber mark and date range instead. Each result row has **PDF** and **XML**
buttons under **Actions**.

![Multiple Invoices / Statements: documents issued in the last 30 days](images/02-issued-documents.png)

### Look up a timber mark's appraisals

1. **Queries › Timber Mark Information**.
2. Enter the timber mark and select **Search**, then select the mark in the
   results.
3. The page opens on the latest confirmed appraisal. **Details** shows its
   **Appraisal Information**, and the **Appraised Species / Cruise Volume**,
   **Stumpage Rates** and **Species / Grade / Product Rates** tabs show its
   figures.
4. To see an earlier appraisal, open the **Appraisal History** tab and select
   its row. The page reopens on that appraisal, and every tab now shows its
   figures. Use your browser's back button to return to the one you saw
   before.

### Choose a file type, region or billing type

- **File Type** lists the same groups as the old system (**Crown Land**,
  **Major Tenures**, **BC Timber Sales**, **Woodlot Licences** and so on).
  Each group covers all the file types in it. **All Land** covers every file
  type.
- **Region/District** lists the current natural resource regions, then the
  districts, each as code and name (for example *DCR - Campbell River Natural
  Resource District*). On **Billing History**, **Scaling History** and **List of
  Invoices and Volume Statements** it also offers **Coast Area**, **North
  Area** and **South Area**, which cover all the regions in that area.
- **Billing Type** on **Billing History** and **Scaling History** is a set of
  check boxes: **Normal**, **Cruise Based**, **Waste** and **Beachcomb**.
  **Normal** is ticked to start with, and at least one must be ticked.

### Find ratio statements

On **Queries › Multiple Invoices / Statements**, choose the ratio statement
document type. Each ratio statement shows its year-to-date **Total Volume**
(sample volume) and **Total Weight** (sample volume divided by the ratio).
Statements from a default ratio show a volume and weight of 0.

Weight scale invoices show their **Total Weight**: the weight of all the
return's loads. A cancellation shows a negative weight, like its volume and
value.

### Check that statements reached a client

1. **Queries › Transmission Records for Invoices and Statements**.
2. Enter the client number, and a location if needed, and the date range.
3. Select **Search**.

Users with the Document Receiver role can also choose **Associated
Locations** to cover every client location in their data domain.
