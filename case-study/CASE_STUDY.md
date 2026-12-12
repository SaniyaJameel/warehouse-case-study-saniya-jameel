# Case Study Scenarios to discuss

## Scenario 1: Cost Allocation and Tracking
**Situation**: The company needs to track and allocate costs accurately across different Warehouses and Stores. The costs include labor, inventory, transportation, and overhead expenses.

**Task**: Discuss the challenges in accurately tracking and allocating costs in a fulfillment environment. Think about what are important considerations for this, what are previous experiences that you have you could related to this problem and elaborate some questions and considerations

**Questions you may have and considerations:**

**Challenges**
- Shared costs have no obvious owner. A truck serves several Stores, and a Warehouse stocks Products for many Stores, so most costs must be allocated by a rule (volume, order lines, pallet positions, distance), and each rule favours a different party.
- Costs arrive from different systems (payroll, transport invoices, WMS, rent) at different times and levels of detail. Invoices come weeks after the activity, so the period is never final on day one.
- Master data changes underneath the costs. In this system a Warehouse can be replaced while its Business Unit Code is reused, so a cost booked to "MWH.001" needs the date to know which physical warehouse it belongs to.

**Related experience**
I have not built a cost allocation system for fulfilment, but my recent work on the deposits side of a core banking engine has the same underlying problems, with money movements instead of warehouse costs:
- Operational data and the ledger drifting apart. I investigated cases where general-ledger journal entries were missing for transactions that did exist, and worked on the related data migration. What I took from it: every booked amount needs a link back to its source record, and a reconciliation has to run all the time instead of only after someone notices a difference.
- Late and backdated data. On a deposit-limit monitoring feature, breach detection had to stay correct when backdated transactions arrived for a period already evaluated. Late transport invoices and corrected timesheets are the same situation, so I would design for "the past can still change" from the start.
- Rules in configuration instead of code. I led a feature that replaced hard-coded cash outflow behaviour with rules the client configures through an API, including the order in which balances are consumed and how a charge is distributed. Cost allocation rules have the same nature: each business wants them slightly different and they change over time, so I would not hard-code them.
- Volume. Those features were tested with thousands of accounts and millions of transactions. An allocation run that is correct on a sample but too slow for a month-end close does not help anyone.

**What I would build towards**
- Every cost record carries: cost type, amount, period, source document, and the unit it belongs to (the warehouse record, not only the Business Unit Code).
- Direct costs are booked straight to a Warehouse or Store. Shared costs go through allocation rules that are stored with a version and an effective date, so a report can always be reproduced and explained.
- Actual and accrued costs are kept apart, so late invoices correct an estimate instead of silently changing history.

**Questions I would ask first**
- What decisions will this data drive (pricing, store profitability, warehouse performance)? That determines the granularity: per Warehouse, per Store, or per Product per Store.
- Who owns the allocation rules, and do Finance and Operations already agree on them?
- How accurate and how fast does it need to be? Monthly close accuracy is a very different system from daily operational steering.
- Which source systems exist today, and which of them is the source of truth for each cost type?

## Scenario 2: Cost Optimization Strategies
**Situation**: The company wants to identify and implement cost optimization strategies for its fulfillment operations. The goal is to reduce overall costs without compromising service quality.

**Task**: Discuss potential cost optimization strategies for fulfillment operations and expected outcomes from that. How would you identify, prioritize and implement these strategies?

**Questions you may have and considerations:**

**Where the savings usually are**
- Transportation: route and load consolidation, and assigning each Store to the Warehouses that can serve it cheapest. The bonus feature in this assignment (which Warehouse fulfils which Product for which Store) is exactly the data needed for that decision.
- Labour: staffing that follows forecasted volume, less overtime, and better slotting so pickers walk less.
- Inventory: lower safety stock and less slow-moving stock, which reduces both capital and storage cost.
- Capacity: location data here shows a maximum capacity per location. Warehouses running far below capacity are candidates for consolidation; ones at the limit cause expensive overflow.

**How I would identify and prioritise**
1. Establish a baseline first (cost per order line, per pallet, per Store delivery). Without Scenario 1 in place, savings cannot be proven.
2. Rank ideas by expected saving against effort and risk to service level. Start with changes that are reversible and need no investment (assignment rules, routes) before structural ones (closing or replacing a Warehouse).
3. Pilot in one region, compare against the baseline and a control group, then roll out.

**Guardrail**: every initiative gets a service metric next to its cost metric (on-time delivery, stock-outs at the Store). A saving that moves the cost to the Store through empty shelves is not a saving.

**Questions**
- What does "service quality" mean in numbers, and what level is non-negotiable?
- Which costs are fixed by contract in the short term (leases, carrier agreements)?
- Is the goal a lower total cost, or a lower cost per unit while volume grows?

## Scenario 3: Integration with Financial Systems
**Situation**: The Cost Control Tool needs to integrate with existing financial systems to ensure accurate and timely cost data. The integration should support real-time data synchronization and reporting.

**Task**: Discuss the importance of integrating the Cost Control Tool with financial systems. What benefits the company would have from that and how would you ensure seamless integration and data synchronization?

**Questions you may have and considerations:**

**Why it matters**
Finance and Operations must look at the same numbers. If the Cost Control Tool and the ledger disagree, people stop trusting the tool and go back to spreadsheets. Integration also removes manual re-keying, shortens the month-end close, and gives an audit trail from a report line back to the source document.

**How I would approach it**
- Decide the source of truth per data type. Typically the ERP owns the chart of accounts, cost centres and posted actuals; the Cost Control Tool owns allocations and operational detail. Data flows one way per type.
- Agree a shared key. Warehouses and Stores must map to cost centres. Because Business Unit Codes are reused on replacement, the mapping needs validity dates.
- Prefer events or change feeds over nightly batch files where the financial system allows it, with idempotent processing (a unique key per posting) so a retry never books a cost twice.
- Only send data after it is committed on our side. Task 2 of this assignment is the small version of this problem: the legacy system is notified after the transaction commits. For financial data I would go one step further and use an outbox table, so a message is never lost if the receiving system is down.
- Run an automatic reconciliation (totals per period and cost centre on both sides) and alert on differences, instead of assuming the sync works.

**On "real-time"**: I would challenge this requirement. Operational dashboards benefit from near real-time; ledger postings follow accounting periods and approvals. Asking which decisions really need data within minutes avoids paying for real-time everywhere.

**Questions**
- Which financial systems are involved, and what interfaces do they offer (API, events, files)?
- What happens to data for a period that Finance has already closed?
- Who resolves a reconciliation difference, and within what time?

## Scenario 4: Budgeting and Forecasting
**Situation**: The company needs to develop budgeting and forecasting capabilities for its fulfillment operations. The goal is to predict future costs and allocate resources effectively.

**Task**: Discuss the importance of budgeting and forecasting in fulfillment operations and what would you take into account designing a system to support accurate budgeting and forecasting?

**Questions you may have and considerations:**

**Why it matters**
A budget turns cost tracking into control: it defines what "too expensive" means before the money is spent. Forecasting lets the company plan labour, transport contracts and Warehouse capacity ahead of demand peaks instead of reacting with overtime and spot-rate transport.

**What I would take into account**
- Cost drivers, not just last year plus a percentage. Fulfilment costs follow volume (order lines, pallets, deliveries), so the model should forecast the drivers and derive the cost, split into fixed (rent), step-fixed (an extra shift) and variable (transport per km).
- Seasonality and known events: peaks, promotions, new Store openings, and planned Warehouse replacements.
- Granularity that matches accountability. Budget at the level where someone can act on it, usually per Warehouse and Store per month.
- Versions and scenarios. Keep the original budget, each re-forecast and the actuals side by side, and allow what-if scenarios (volume +10%, fuel +15%).
- Capacity limits as constraints. The location limits in this system (maximum number of Warehouses and maximum capacity) are hard boundaries a forecast must respect: growth beyond them means a new location, which is a step in cost.
- Variance analysis as the feedback loop: split each difference into volume, price and efficiency, and measure forecast accuracy so the model improves.

**Questions**
- How good is the historical data, and how many years are usable?
- What is the planning horizon and how often is the forecast revised?
- Start simple (driver-based model) and only add statistical or ML forecasting where it measurably beats the simple one?

## Scenario 5: Cost Control in Warehouse Replacement
**Situation**: The company is planning to replace an existing Warehouse with a new one. The new Warehouse will reuse the Business Unit Code of the old Warehouse. The old Warehouse will be archived, but its cost history must be preserved.

**Task**: Discuss the cost control aspects of replacing a Warehouse. Why is it important to preserve cost history and how this relates to keeping the new Warehouse operation within budget?

**Questions you may have and considerations:**

**What happens in the system**
A replacement archives the current Warehouse and creates a new one with the same Business Unit Code. The archived record is kept, not deleted, so the business unit has a continuous history.

**Why the cost history must be preserved**
- It is the baseline. Whether the new Warehouse is "within budget" or "better than the old one" can only be answered by comparing against what the old one cost per unit handled.
- It justifies the investment. The business case for the replacement was built on the old costs; afterwards the company needs to check whether the promised savings arrived.
- Audit and accounting. Past periods must remain reproducible, and the old site still produces costs after closing (lease end, decommissioning, write-offs).

**The main risk: mixing the two under one code**
Because the code is reused, costs must be attached to the specific warehouse record (the internal id with its created/archived dates), and only rolled up to the Business Unit Code for the long-term view. Otherwise a late invoice for the old building lands on the new one and distorts its first months.

**Keeping the new operation within budget**
- Treat the transition as its own budget: moving stock, running two sites in parallel, and ramp-up inefficiency are one-off costs and should not pollute the run-rate comparison.
- Set the new Warehouse's budget from the old baseline, adjusted for the differences that motivated the replacement (capacity, rent, automation).
- The validations in the code support this: the new Warehouse must hold the old stock and report the same stock figure, so inventory value carries over without a gap.

**Questions**
- Do costs keep arriving for the archived Warehouse, and until when?
- Is there an overlap period where both sites operate, and how should that be reported?
- Should budgets be owned by the Business Unit (continuous) or by the physical Warehouse (restarts at replacement)?

## Instructions for Candidates
Before starting the case study, read the [BRIEFING.md](BRIEFING.md) to quickly understand the domain, entities, business rules, and other relevant details.

**Analyze the Scenarios**: Carefully analyze each scenario and consider the tasks provided. To make informed decisions about the project's scope and ensure valuable outcomes, what key information would you seek to gather before defining the boundaries of the work? Your goal is to bridge technical aspects with business value, bringing a high level discussion; no need to deep dive.
