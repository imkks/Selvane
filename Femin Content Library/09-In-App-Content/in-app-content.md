# In-App Content (from `res/values/strings.xml`)

Educational and motivational copy that lives inside the app's string resources rather than in a content JSON file.

| File | What it contains | Rows |
|---|---|---:|
| `module-guides.csv` / this file | Question & answer content for 8 in-app guide modules | 49 Q&As |
| `info-cards.csv` | Descriptions of 15 guide/info cards | 15 |
| `daily-messages.csv` | Cycle-phase tips, daily notes, pregnancy baby messages, postpartum recovery messages and phase notifications | 772 |
| `app-strings.csv` | Complete English string table of the app (UI copy + content + third-party SDK strings, grouped) | 3,112 |

## Daily messages by program

| Program | Messages | Phases | Message types |
|---|---:|---|---|
| Period & cycle | 174 | Day before ovulation, Follicular, Low-fertility days, Luteal, Overdue, Ovulation day, PMS, Period, Post-ovulation, Post-period, Pre-ovulation, Pre-ovulation (early), Pre-period | daily, note, phase notification, tips |
| Trying to conceive | 174 | Day before ovulation, Follicular, Low-fertility days, Luteal, Overdue, Ovulation day, PMS, Period, Post-ovulation, Post-period, Pre-ovulation, Pre-ovulation (early), Pre-period | daily, note, phase notification, tips |
| Pregnancy — baby's daily message | 301 | Pregnancy | baby message |
| Postpartum recovery | 123 | Postpartum | daily message, note, tips |

- **Period & cycle** (174): 135 `daily` / `note` / `tips` lines for period (10 days), follicular (6), pre-ovulation (3), ovulation day, post-ovulation (3), luteal (9), PMS (3), post-period (3) and overdue (plus random variants), and 39 cycle-phase notifications.
- **Trying to conceive** (174): the same structure, worded for someone trying to get pregnant.
- **Pregnancy — baby's daily message** (301): 43 weeks (weeks 0–42 × 7 days) of short first-person messages from the baby.
- **Postpartum recovery** (123): days 1–41, each with a daily message, a note and a tip.
- Some source strings contain `%1$d` placeholders (Android day formatting) and a few emoji were already replaced by `�` in the extracted resource file; both are kept verbatim.

---

## Guide modules (full Q&A)

### Cycle Clarity

_Module id: `cycle_clarity` · 6 questions_

- **1st section article title:** Menstrual Cycle and Health
- **2nd section article title:** Irregularities and Concerns
- **3rd section article title:** Vaginal Health

**Q1. What are the symptoms of a vaginal infection, and how can it be prevented?**

Symptoms of a vaginal infection include itching, burning, abnormal discharge (changes in smell, color, or consistency), pain during urination, and discomfort during sexual intercourse. To prevent it, wear cotton underwear, keep the genital area clean and dry, avoid scented products, and practice safe sex.

**Q2. When should I see a gynecologist?**

You should see a gynecologist if you experience irregular periods, excessive pain, abnormal bleeding, changes in vaginal discharge, or if you suspect pregnancy. It’s also important to visit the doctor if you experience symptoms of sexually transmitted infections or menopause. Regular visits for routine check-ups and Pap smears are also recommended.

**Q3. Is my menstrual cycle irregular?**

A normal menstrual cycle lasts between 21–35 days. If your periods occur outside this range or vary significantly each month, your cycle may be irregular. Stress, hormonal imbalances, weight changes, and certain health conditions can cause irregularity. Consulting a healthcare professional can help.

**Q4. How can I keep my energy levels high during my period?**

Balanced nutrition and adequate water intake can boost your energy levels. Eating foods rich in iron and vitamins is essential. Light exercise, maintaining a good sleep routine, and avoiding caffeine and sugary foods can also help you stay energized.

**Q5. What are the symptoms of PMS (Premenstrual Syndrome)?**

PMS symptoms include mood changes (irritability, feelings of depression), breast tenderness, bloating, headaches, fatigue, and changes in appetite. These symptoms usually appear before menstruation and decrease once the period begins.

**Q6. How does stress affect the menstrual cycle?**

Stress can disrupt hormonal balance, leading to delays or irregularities in the menstrual cycle. High levels of stress can interfere with ovulation or change the amount and duration of menstrual bleeding. Stress management techniques, meditation, and regular exercise can help regulate your cycle.

### Early Pregnancy Guide

_Module id: `early_pregnancy` · 5 questions_

- **1st section article title:** Safety of Treatments, Vaccinations, and Lifestyle Choices
- **2nd section article title:** Physical Changes and Symptoms
- **3rd section article title:** Health Concerns and Regular Checkups

**Q1. Why do I feel constantly tired during pregnancy?**

Increased progesterone levels, a faster metabolism, and your body working harder to support the baby can cause fatigue during pregnancy. This tiredness is often more pronounced in the first and third trimesters. Getting enough rest and sleep is important, and maintaining a balanced diet can help boost your energy levels.

**Q2. When do regular check-ups start during pregnancy?**

Regular check-ups typically begin between 8-12 weeks of pregnancy. During the first visit, a general health screening is performed, and your doctor begins tracking the pregnancy. These check-ups become more frequent in the second trimester and are usually scheduled every two weeks during the third trimester.

**Q3. Does smoking and alcohol use affect my baby?**

Yes, smoking and alcohol use can negatively impact your baby's development. Smoking increases the risk of low birth weight and preterm birth, while alcohol can harm brain development and cause fetal alcohol syndrome. It is recommended to completely avoid these substances during pregnancy.

**Q4. What physical changes should I expect in the early months of pregnancy?**

In the early months, symptoms like nausea, fatigue, breast tenderness, mild cramps, and mood swings due to hormonal changes are common. You may also experience water retention and an increase in the frequency of urination. These signs are typical during the first few weeks of pregnancy.

**Q5. When does the baby bump start to show, and when does it grow faster?**

The baby bump typically starts to become noticeable in the early second trimester, around 12-16 weeks. As your baby grows, you'll notice your bump growing faster during the third trimester. However, the timing can vary from person to person.

### Get Pregnant

_Module id: `get_pregnant` · 6 questions_

- **Calendar info first box text:** Lower pregnancy chance days. The likelihood of pregnancy is low.
- **Calendar info second box text:** Higher chance of pregnancy. If the Blue icon is a flame, it represents your top ovulation day. Your chance of getting pregnant is highest today. Unprotected sex is recommended on these days.
- **Calendar info second box title:** Days marked with Blue:
- **Calendar info title:** Ovulation Calendar Info
- **Calendar title:** Ovulation Calender
- **1st section article title:** Understanding Pregnancy and Fertility
- **2nd section article title:** Pregnancy Symptoms and Timing
- **Start here:** Ready to Conceive? Start Here!

**Q1. How can I track ovulation to increase my chances of getting pregnant?**

Ovulation can be tracked by monitoring basal body temperature, observing changes in cervical mucus or using ovulation prediction kits. The fertile window typically covers the days leading up to and including ovulation, so timing intercourse during this period can increase the chances of conception. You can enter your period in the Femin app to track ovulation. Femin will send you a notification before the day of ovulation.

**Q2. What are the best ways to increase fertility?**

Maintaining a healthy lifestyle, including a balanced diet, regular exercise, and avoiding smoking or excessive alcohol consumption, can increase fertility. Tracking ovulation and timing intercourse during the fertile window also improves chances of conception. Consulting with a healthcare provider for personalized advice is beneficial if pregnancy doesn’t occur after a year of trying.

**Q3. How often should we have sex to maximize our chances of conception?**

To maximize your chances of getting pregnant, it’s recommended to have sex every 1–2 days during your fertile window, which is the five days leading up to ovulation and the day of ovulation itself. Regular intercourse throughout the month is also beneficial, but focusing on this window increases the likelihood of sperm meeting the egg.

**Q4. Are there any specific foods or supplements that can boost fertility?**

A balanced diet rich in fruits, vegetables, whole grains, and lean proteins can support fertility. Key nutrients like folic acid, iron, and omega-3 fatty acids are important. Supplements such as folic acid and prenatal vitamins can help prepare your body for pregnancy. Avoiding excessive caffeine, alcohol, and processed foods can also improve fertility.

**Q5. How long does it usually take to get pregnant?**

On average, it can take a healthy couple up to a year to conceive. About 80% of couples will conceive within six months, and 85% within a year. If you’re over 35, the timeline may be shorter, and you might want to seek medical advice if you’re not pregnant after six months of trying.

**Q6. What are the early signs of pregnancy to look out for?**

Early signs of pregnancy can include a missed period, nausea (often called morning sickness), breast tenderness, fatigue, frequent urination, and mild cramping. Some women may also experience food aversions, mood swings, or light spotting known as implantation bleeding. However, these symptoms can vary widely from person to person.

### Mastering Period

_Module id: `mastering_period` · 10 questions_

- **1st section article title:** Managing PMS and Period Pain
- **2nd section article title:** Understanding Your Period and Staying Active
- **3rd section article title:** Sex During Your Period

**Q1. Is it safe to have sex during my period, and are there any risks?**

Yes, it is generally safe to have sex during your period. However, there is a slightly higher risk of infection due to the presence of blood. It’s also important to remember that while the chances are low, pregnancy can still occur if you’re not using protection.

**Q2. Can unprotected sex during my period lead to pregnancy?**

Yes, unprotected sex during your period can result in pregnancy, though the chances are lower. Sperm can survive in the body for a few days, and if you ovulate shortly after your period, pregnancy is possible.

**Q3. How do birth control pills affect my period?**

Birth control pills usually regulate your cycle, reduce bleeding, and ease period cramps. When taken consistently, they prevent ovulation and lower the risk of pregnancy. Some people may experience irregular cycles at first, but they often stabilize over time.

**Q4. What are the most common PMS symptoms, and how can I manage them?**

Common PMS symptoms include mood swings, bloating, headaches, and cramps. Managing them can involve lifestyle changes such as eating a balanced diet, staying hydrated, and exercising. Over-the-counter pain relievers and reducing caffeine or salt intake can also help.

**Q5. Is it normal to have mood swings or feel anxious during my period?**

Yes, hormonal fluctuations during your cycle can cause mood swings or anxiety. These feelings are a normal part of PMS. Techniques like relaxation, exercise, and talking to a healthcare provider can help manage these emotions.

**Q6. What should I do if my period is late?**

If your period is late and pregnancy is possible, consider taking a pregnancy test. Stress, changes in weight, and hormonal imbalances can also cause delays. If your period is consistently late or irregular, consulting a doctor is recommended.

**Q7. How do I know if my period is irregular or not?**

A regular period typically occurs every 21 to 35 days. If your cycle varies significantly each month, or if you frequently miss periods, this may indicate an irregular cycle. Tracking your cycle over several months can help identify patterns.

**Q8. Could I get pregnant if I have sex during my period?**

Although it’s less likely, pregnancy is still possible if you have unprotected sex during your period. Sperm can live in the reproductive system for several days, and if you ovulate shortly after your period, conception could occur.

**Q9. Can I get pregnant right after my period ends?**

Yes, it is possible to get pregnant right after your period ends. Sperm can survive in your body for several days, and if you ovulate soon after your period, the chances of pregnancy increase.

**Q10. What should I do if I have regular periods but still struggle to get pregnant?**

If you’re struggling to get pregnant despite having regular periods, it might be a good idea to consult a doctor. You can try using ovulation tests, checking hormone levels, and undergoing a general health evaluation to make conception easier.

### Pregnancy Prevention (Low-Risk Days)

_Module id: `period` · 6 questions_

- **Calendar info first box text:** Lower risk days. Pregnancy likelihood is low.
- **Calendar info first box title:** Empty Days:
- **Calendar info second box text:** Higher risk of pregnancy. Avoid unprotected sex on these days.
- **Calendar info second box title:** Days with Stop Signs:
- **Calendar info third box text:** For more accurate data, keep track of your period. This calendar is for informational purposes only. Consult a healthcare professional for precise protection and information.
- **Calendar info third box title:** Note:
- **Calendar info title:** Low Risk Days Calendar shows ovulation periods and pregnancy risks.
- **Calendar title:** Low-Risk Days: Your Safe Sex Calendar
- **1st section article title:** Maximizing Birth Control Effectiveness
- **Home title:** Pregnancy Prevention
- **2nd section article title:** Sexual Activity and Pregnancy Risk

**Q1. What are the different types of birth control available?**

There are several types of birth control, including hormonal methods (like birth control pills, patches, and injections), barrier methods (such as condoms and diaphragms), intrauterine devices (IUDs), sterilization procedures, and natural methods like fertility awareness. Each method works differently to prevent pregnancy, so it’s important to choose one that fits your lifestyle and health needs.

**Q2. How effective is birth control?**

The effectiveness of birth control varies by method. For example, IUDs and implants are over 99% effective, while birth control pills, patches, and rings are about 91% effective with typical use. Condoms are around 85% effective with typical use. It’s important to use any birth control method consistently and correctly to maximize its effectiveness.

**Q3. Can birth control cause weight gain?**

Some hormonal birth control methods, like the birth control shot, have been associated with weight gain in some women, but this is not a common side effect for most methods. The pill, patch, and ring typically do not cause significant weight gain. If you’re concerned about this side effect, talk to your healthcare provider about your options.

**Q4. Can I still get pregnant if I’m on birth control?**

While no birth control method is 100% effective, the chances of getting pregnant while using birth control correctly and consistently are very low. However, missing doses of birth control pills, not replacing a patch or ring on time, or not using condoms correctly can increase the risk of pregnancy.

**Q5. What are the side effects of birth control pills?**

Common side effects of birth control pills include nausea, headaches, breast tenderness, and mood changes. These side effects often decrease after the first few months of use. Serious side effects are rare but can include blood clots, stroke, or heart attack, especially in smokers over the age of 35.

**Q6. Do I need to take a break from birth control pills?**

There is no medical need to take a break from birth control pills if you’re using them without side effects and they’re working well for you. Continuous use of birth control pills is safe, and taking a break could increase your risk of unintended pregnancy.

### Pregnancy & Intimacy

_Module id: `pregnancy_and_intimacy` · 5 questions_

- **1st section article title:** Pregnancy and Sexual Safety
- **2nd section article title:** Tips for a Healthy Sex Life
- **3rd section article title:** Safe and Enjoyable Intimacy

**Q1. Is sex during pregnancy safe?**

Yes, sex during pregnancy is generally safe for most women. The baby is well-protected by the amniotic sac and uterus. Unless you have specific health concerns, intimacy is usually not an issue.

**Q2. What positions are most comfortable during pregnancy?**

Positions like side-lying or being on top are often more comfortable during pregnancy. These reduce pressure on your abdomen and allow better flexibility. Experimenting can help you find what works best.

**Q3. Can sex during pregnancy harm the baby?**

No, the baby is protected by the amniotic sac, uterine walls, and a mucus plug. These create a barrier that keeps the baby safe during intercourse. Normal sexual activity does not harm the baby.

**Q4. Is it normal to feel less desire for sex during pregnancy?**

Yes, hormonal shifts, fatigue, and physical changes can lower your libido. Many women experience fluctuating desire at different stages of pregnancy. This is completely natural and temporary.

**Q5. Is bleeding after sex during pregnancy normal?**

Light spotting after sex can occur due to increased blood flow to the cervix. This is usually harmless and stops quickly. If it persists, it’s worth monitoring for further evaluation.

### Pregnancy Yoga

_Module id: `pregnancy_yoga` · 5 questions_

**Q1. Is yoga safe during pregnancy?**

Yes, yoga is generally safe during pregnancy, but it’s important to focus on pregnancy-specific poses and avoid certain movements that may strain the body.

**Q2. Do yoga poses help during labor?**

Yes, some yoga poses can help strengthen muscles and increase flexibility, which can ease the birth process.

**Q3. Can I do yoga in the first trimester?**

Light yoga exercises are safe in the first trimester, but heavy poses and movements that strain the abdominal muscles should be avoided.

**Q4. What should I look for in a pregnancy yoga class?**

Ensure the instructor is experienced and the class offers safe and appropriate poses. Stop immediately if you feel any discomfort.

**Q5. Does yoga help with labor pain?**

Yes, yoga helps provide relaxation and teaches breathing techniques that can assist with pain management during labor.

### Preparing for Birth and Beyond

_Module id: `pregnant` · 6 questions_

- **1st section article title:** Preparing for Birth and Labor
- **2nd section article title:** Postpartum Recovery and Care
- **Title:** Preparing for Birth and Beyond

**Q1. What should I pack in my birth bag?**

Your birth bag essentials should include comfortable clothing, toiletries, maternity pads, nursing bras, and items to help with relaxation and comfort during labor, such as a pillow or a favorite book. Don’t forget to pack essentials for your baby, like diapers, a going-home outfit, and a blanket.

**Q2. How long does it take to heal after giving birth?**

Postpartum healing varies, but most women begin to feel better within 6 weeks. Vaginal tears or C-section incisions may take longer to heal, and complete recovery can take several months. Rest, proper nutrition, and following your healthcare provider’s advice are crucial for a smooth recovery.

**Q3. When will my periods start again after pregnancy?**

The return of your period depends on factors like breastfeeding. If you’re not breastfeeding, your period may return 6–8 weeks postpartum. If you’re breastfeeding, it could be delayed for several months, as prolactin, the hormone that stimulates milk production, can suppress ovulation.

**Q4. How soon can I use tampons after giving birth?**

It’s generally recommended to wait until after your 6-week postpartum check-up before using tampons. This allows time for your body to heal from any vaginal tears, C-section incisions, and postpartum bleeding (lochia) to subside.

**Q5. How much weight do you lose after giving birth?**

Most women lose about 10–12 pounds immediately after giving birth due to the baby, placenta, and amniotic fluid. Additional weight loss happens gradually over the following weeks as your body sheds retained fluids and your uterus shrinks back to its pre-pregnancy size.

**Q6. What should I know about postpartum bleeding and how long does it last?**

Postpartum bleeding, known as lochia, is normal and can last from 2 to 6 weeks. It starts heavy, like a period, and gradually lightens in flow and color. It’s important to use maternity pads initially and to consult your healthcare provider if you experience heavy bleeding or pass large clots.

---

## Info cards

| Card id | Description |
|---|---|
| `am_i_pregnant` | Wondering if you’re expecting? Track early symptoms and check your cycle in Femin to get insights. Every step brings you closer to understanding your body’s signals. |
| `comfort_on_your_period` | Your menstrual cycle can bring mood swings, cramps, and discomfort. This guide offers practical tips to manage PMS symptoms, ease cramps naturally, and stay active. Discover ways to understand your body’s signals and find comfort throughout your cycle. |
| `cycle_clarity` | The female body embarks on an incredible journey each month. Discover what’s happening at every stage of your cycle and get to know your body better. From the effects of stress to heavy bleeding, from PMS to vaginal health, unlock the mysteries of your body and take control of your cycle, feeling empowered every step of the way. |
| `early_pregnancy_guide` | Navigating the first trimester can be exciting and overwhelming. This guide provides essential information on common symptoms, physical changes, and important health considerations for a healthy start to your pregnancy. |
| `get_pregnant` | Ready to start your journey? Tracking your cycle and timing can make all the difference. Log your periods in Femin, and we’ll notify you when it’s the best time to try. ���� |
| `getting_ready_for_birth` | Prepare for your big day with essential information and practical tools. From packing your birth bag to understanding labor stages, find everything you need to feel confident and ready. |
| `irregularities_and_concerns` | Each month, the female body faces unique changes. Explore cycle stages, from stress impacts to heavy bleeding, PMS, and vaginal health. Understand irregularities and concerns, and take control of your cycle with confidence |
| `postpartum_recovery_and_care` | Support your recovery with guidance on postpartum care. Explore essential tips for healing, self-care, and adjusting to life with your newborn. |
| `pregnancy_information_tips` | From managing everyday discomforts to making informed decisions about your health and well-being, this section offers practical advice and answers to frequently asked questions throughout your pregnancy journey. |
| `pregnancy_intimacy_faqs` | Pregnancy brings changes, but intimacy can still thrive. Learn how to address concerns, adapt to physical changes, and keep the spark alive throughout this unique journey. |
| `prenancy_yoga` | Pregnancy brings many changes to the body, which can lead to discomfort and stress. Yoga is a great way to address these changes by providing both relaxation and flexibility. It helps alleviate pain and promotes overall well-being during this special time. |
| `preventing_pregnancy_tips` | Preventing pregnancy involves a variety of methods, including hormonal, barrier, natural, and surgical options. The goal is to provide control over family planning and prevent unintended pregnancies. |
| `reduce_pregnancy_risk` | Reducing pregnancy risk is achieved through various methods, such as hormonal, barrier, natural, and surgical approaches. These options offer effective ways to manage family planning and avoid unplanned pregnancies. |
| `sex_on_your_period` | Your period can impact intimacy and sex life. Learn how your cycle affects desire, find ways to navigate intimacy during your period, and get expert insights for feeling confident and in control. |
| `sex_pregnancy_safety` | Addressing common concerns about intimacy during pregnancy. Learn about safe positions, potential risks, and tips for a healthy and enjoyable sexual experience. |
