---
title: Scanned pages per month
identifier: intranda_statistics_scanned_pages
description: Statistics plugin for cross-project evaluation of digitisation output grouped by freely configurable categories
published: true
keywords:
    - Goobi workflow
    - Plugin
    - Statistics Plugin
---

## Introduction
This statistics plugin enables the evaluation of digitisation output across multiple Goobi projects. It does not count completed workflow steps, but the change in the number of master images per month, taken from the image count history of the processes. Results are grouped according to freely configurable categories, each made up of named groups of projects, and displayed as a table showing the number of digitised pages and the percentage share for each month. The results can also be downloaded as an Excel file.


## Installation
To use the plugin, the following files must be installed:

```bash
/opt/digiverso/goobi/plugins/statistics/plugin-statistics-scanned-pages-base.jar
/opt/digiverso/goobi/plugins/GUI/plugin-statistics-scanned-pages-gui.jar
/opt/digiverso/goobi/config/plugin_intranda_statistics_scanned_pages.xml
```


## Permissions
Access to the plugin is restricted. If a user lacks the required role, the page can still be opened but shows a corresponding notice instead of the evaluation:

![Notice shown when the permission is missing](screen1_en.png)

For a user to work with the plugin, their user group needs the following roles:

| Permission | Description |
|---|---|
| `Plugin_statistics_scanned_pages` | Grants access to the plugin `Scanned pages per month` and enables cross-project evaluation of digitisation output. |
| `Statistics_Menu` | Displays the `Statistics` menu. Without this role the plugin cannot be reached. |
| `Statistics_Plugins` | Displays the statistics plugins within the `Statistics` menu. |

To assign the roles to a user group, open the Goobi administration interface and navigate to `Administration` > `User groups`. Select the desired group or create a new one. The two roles `Statistics menu` and `Statistics plugins` can be taken directly from the list of available rights. Enter the plugin's own role `Plugin_statistics_scanned_pages` into the `Add individual right` field and confirm it:

![Assigning the required roles to a user group](screen2_en.png)

After saving, the role appears in the list of assigned rights. As individually granted rights have no translation, it is displayed there as `rights_Plugin_statistics_scanned_pages`.

Please note that users with superadmin status bypass all permission checks. For them the plugin is visible even if the role has not been assigned.


## Overview and Functionality
Once the plugin has been correctly installed and configured, it can be found under the `Statistics` menu item.

The `Selection` area determines what is evaluated:

| Field | Description |
|---|---|
| `Period from` | Optional. Limits the evaluation to changes recorded on or after this date. |
| `Period to` | Optional. Limits the evaluation to changes recorded on or before this date. The whole day is included. |
| `Type` | Mandatory. Determines which of the configured categories is used for grouping. Every category is one choice, in the order of the configuration. The first one is pre-selected. |

If the consistency check is enabled in the configuration, the `Selection` area additionally contains the checkbox `Full consistency check (counts the files of every process)`. It is described in the section [Consistency check](#consistency-check).

Both date fields can be used independently of one another and both dates are inclusive. If they are left empty, the entire available period is evaluated.

The month columns show how many master images were added in that month. The evaluation does not depend on workflow steps: it makes no difference which step has been completed or how often steps were run again.

### Evaluation by category
The category selected under `Type` determines how the projects are grouped. Each group appears as a bold row holding the summed values, with the individual projects of the group listed below it. For every month, the page count and the percentage share of that month's total volume are shown. The `Total` column on the right sums up the selected period.

![Evaluation by category](screen3_en.png)

Since a project can belong to different groups in each category, the same body of data can be viewed from several angles by switching the `Type` — for example once by material type and once by organisational assignment.

![Evaluation with a different category](screen4_en.png)

Below the table, the complete evaluation is available as an Excel file via the `Download Excel` button. The Excel file contains the same numbers as the page, as values without formulas.

### Language of the output
The names of the months, the label of the total, the heading of the project column and the number formats follow the language of the Goobi user interface. This applies to the page as well as to the Excel file. `Deutsch (CH)` formats numbers like `Deutsch`. The label of the total and the heading of the project column are taken from the Goobi message files. The names of categories, groups and projects are shown exactly as they are written in the configuration and are never translated.


### How pages are counted
The plugin uses the image count history that Goobi keeps for every process. Each time Goobi records a change in the number of master images of a process, it stores the difference to the previously recorded count together with the date. The plugin sums these differences per project and month. A month therefore shows the net change in the number of master images:

- If images are replaced and the number of images stays the same, the change is 0.
- If images are deleted, the change is negative, and the month is reduced accordingly.
- If a step is reset or a correction loop is run, nothing is counted twice, because only a changed number of images produces a new entry.

Goobi records the image count in the following situations:

| Trigger | Condition |
|---|---|
| Closing a step (in the interface, automatically, via the REST API or as a follow-up step) | The step has the setting `Update metadata index when finishing`. |
| Closing steps as a batch | The step has the setting `Write images`. |
| Creating a process (in the interface, by import or by copying) | Always. |
| GoobiScript `updateDatabaseCache` | Whenever the script is run. |
| Nightly job (`dailyHistoryAnalyser` in `goobi_config.properties`, by default every night at midnight) | Always, except for swapped-out processes. |

Closing a single step with the setting `Write images` (outside of a batch) does not update the history. Changes that are only recorded by the nightly job are dated with the time of the job run. Please read the section [Known limitations](#known-limitations) in this regard.

### Consistency check
The history shows the image count at the time of the last measurement. If images are changed in the file system without Goobi noticing it, the history differs from the real number of master images until the nightly job has run again. The optional consistency check makes such differences visible. It is disabled by default and is enabled in the configuration (see [Configuration](#configuration)). If it is disabled, the plugin does not access the file system at all.

When the check is enabled, the plugin compares for the processes of the evaluation the sum of all recorded changes with the number of master images actually present in the file system. Processes of the evaluation are those processes of the selected projects that have at least one recorded change in the selected period. The files are counted in the same way as the nightly job does it, including the file suffix configured by `historyImageSuffix` in `goobi_config.properties`. A warning is created only if the two numbers differ. It means that the next run of the nightly job would record a change of this size for the process.

The check works in two modes:

- **Default check:** Only processes are counted whose recorded total differs from the image count stored with the process. This is fast, but it does not find differences if both values happen to be equal.
- **Full check:** All processes of the evaluation are counted. The mode is selected with the checkbox `Full consistency check (counts the files of every process)`. The start value of the checkbox is set by the `fullCheckDefault` parameter.

The warnings are shown in their own red box `Consistency warnings` below the results. The box only appears if the check finds something. It contains a table with the process ID, the title, the project, the recorded total, the real count and the difference. Two further notices can appear in the box:

- the number of processes that are swapped out and were therefore not checked,
- the processes that could not be checked because of an error. The cause is written to the Goobi log.

The warnings do not belong to any month and do not change the numbers in the table. In the Excel file they are exported on a separate sheet `warnings`, which only exists if the check has been run.

Please note that a full check counts the files of every process of the evaluation, and that it runs while the page is being loaded. For large evaluations, such as a whole year, this can take a while.

The check never changes any data and does not write to the history. As the nightly job does, it may however create the `images` folder of a process and its master folder (without `useMasterDirectory` the media folder), if they do not exist yet.


## Configuration
The plugin is configured in the file `plugin_intranda_statistics_scanned_pages.xml` as shown here:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<config_plugin>
    <!-- optional, both values default to false: enabled switches on the consistency check (counts files, may create image folders),
         fullCheckDefault pre-selects the full check that counts the files of every process -->
    <consistencyCheck enabled="false" fullCheckDefault="false" />
    <category name="Collections">
        <group name="Manuscripts">
            <project>Manuscripts A</project>
            <project>Manuscripts B</project>
        </group>
        <group name="Prints">
            <project>Prints A</project>
            <project>Prints B</project>
            <project>Prints C</project>
        </group>
        <group name="Photographs">
            <project>Photographs A</project>
            <project>Photographs B</project>
        </group>
    </category>
    <category name="Departments">
        <group name="Special collections">
            <project>Manuscripts A</project>
            <project>Manuscripts B</project>
            <project>Photographs A</project>
            <project>Photographs B</project>
        </group>
        <group name="Library">
            <project>Prints A</project>
            <project>Prints B</project>
            <project>Prints C</project>
        </group>
    </category>
</config_plugin>
```

Any number of `category` entries can be configured. Each one becomes a choice under `Type`, in the order of the configuration, and the first one is pre-selected. Categories, groups and projects are shown as configured. Repeated group names within a category are merged: the projects are added in the order of the configuration and every project is counted once. Repeated category names are merged in the same way. A category without a `name` is skipped. If no category is configured at all, the plugin shows an error.

The following table provides an overview of the parameters and their descriptions:

Parameter               | Description
------------------------|------------------------------------
`consistencyCheck`       | Optional. Configures the consistency check. If the element is missing, the check is disabled.
`enabled`               | Attribute of `consistencyCheck`. Enables the consistency check if set to `true`. The default is `false`.
`fullCheckDefault`      | Attribute of `consistencyCheck`. Determines whether the checkbox `Full consistency check` is ticked when the page is opened or reset. The default is `false`.
`category`              | Defines a category, which is offered as a choice under `Type`. The value of the `name` attribute is the label of the choice. Any number of categories is possible.
`group`                 | Groups several projects under a named heading. The value of the `name` attribute is displayed as the group label in the results table. Groups with the same name within a category are merged.
`project`               | Specifies the exact name of a Goobi project belonging to the parent group. The name must match the project name in Goobi exactly.

Project names are the most common source of error: if a `<project>` entry does not match the name of a project in Goobi (upper and lower case do not matter), the project is shown with 0 pages in every month, without any error message. If no configured project has data in the selected period, the plugin shows the error `No data found`. In both cases, check the spelling of the project names under `Administration` > `Projects`.


## Known limitations
Because the plugin evaluates the image count history, the following points apply:

- **Dating of the nightly job:** Changes that are only recorded by the nightly job are dated with the time it runs. As the job runs at midnight by default, changes of the last day of a month are assigned to the 1st of the following month. There are two ways to avoid this. Preferably, enable the setting `Update metadata index when finishing` on the step that ends the image work, so that the count is recorded when the step is closed. Alternatively, schedule the job for the evening in `goobi_config.properties`, for example with `dailyHistoryAnalyser=0 0 22 * * ?`.
- **No data without the nightly job:** If `dailyHistoryAnalyser` is empty, the job is disabled and no data is recorded this way. If it was disabled for a while, all changes of that time are dated when it runs again.
- **Months before the first recording:** The first run of the job for a process records all of its existing images at once. Months before the job was active, or before it first saw a process, cannot be reconstructed.
- **Folder:** If `useMasterDirectory` is switched off, Goobi counts the media folder as the master folder. The history does not record which folder was counted, for example if a fallback folder was used.
- **Deleted processes:** If a process is deleted, its history entries remain, but the process is no longer found. It therefore disappears from past months.
- **Moved processes:** If a process is moved to another project, all of its past months are moved with it.
- **Duplicate entries:** The nightly job removes identical duplicate history entries (same date and same value) and records the difference again at the next run, with a new date.
- **Percentages:** Months with a negative change can lead to percentages below 0 % or above 100 %.
- **Group names:** If a group name occurs more than once within a category, these groups are merged. The same applies to repeated category names.
- **Compared to the previous version:** The old evaluation used the exact completion date of the chosen step, so it had no midnight issue. However, that date was overwritten by resets and corrections, and its page count was the process's current image count rather than the count at that time. Therefore numbers for past periods differ from reports made with the old version.


## Upgrade from the Basel statistics plugin
This plugin is the former Basel statistics plugin under a new name. The old names are not supported any more, so the following steps are needed:

1. Remove the old files `plugin-statistics-basel-base.jar` and `plugin-statistics-basel-gui.jar` and install the new files `plugin-statistics-scanned-pages-base.jar` and `plugin-statistics-scanned-pages-gui.jar` (see [Installation](#installation)).
2. Rename the configuration file `plugin_intranda_statistics_basel.xml` to `plugin_intranda_statistics_scanned_pages.xml`.
3. Assign the new right `Plugin_statistics_scanned_pages` to the user groups. The old right `Plugin_statistics_basel` is not evaluated any more.

An existing configuration works unchanged. The order of the choices and the pre-selected choice now follow the order of the categories in the configuration file (previously `Sammlungen` always came first and was pre-selected), and every `<category>` in the file is offered as a choice. One difference: group names that occur more than once within a category are now merged. Until now only one of these groups was kept. The numbers for such groups can therefore be higher than before.
