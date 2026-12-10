import {
  Button,
  Checkbox,
  DatePicker,
  DatePickerInput,
  MultiSelect,
  RadioButton,
  RadioButtonGroup,
  Select,
  SelectItem,
  TextArea,
  TextInput,
} from '@carbon/react';
import { useEffect, useState, type FC, type KeyboardEvent } from 'react';

import ClientComboBox from '@/components/ClientComboBox';
import type { CodeOption } from '@/services/common';
import RequiredLabel from '@/components/RequiredLabel';
import type { FieldDef } from '@/screens/types';

import { useScreenApi } from './screenApi';
import { alphabetical } from './sortOptions';

/** Local yyyy-mm-dd (toISOString would shift the day for Pacific users). */
const toIsoDate = (d: Date | undefined): string => {
  if (!d) return '';
  const mm = String(d.getMonth() + 1).padStart(2, '0');
  const dd = String(d.getDate()).padStart(2, '0');
  return `${d.getFullYear()}-${mm}-${dd}`;
};

/** Tab (not Shift+Tab) on a date input: skip Carbon's jump into the calendar. */
const tabOutOfDate = (e: KeyboardEvent<HTMLDivElement>) => {
  if (e.key === 'Tab' && !e.shiftKey && e.target instanceof HTMLInputElement) e.stopPropagation();
};

interface FieldInputProps {
  field: FieldDef;
  value: string;
  onChange: (value: string) => void;
  idPrefix: string;
  readOnly?: boolean;
  invalidText?: string;
  /** A select's empty choice: "All" in search criteria, "Choose…" on a form. */
  emptyOption?: string;
}

/**
 * One criteria / form field rendered as the matching Carbon input. Shared by
 * SearchScreen criteria tiles, FormScreen and action-prompt modals so every
 * HBS screen's inputs look and validate the same way.
 */
export const FieldInput: FC<FieldInputProps> = ({
  field,
  value,
  onChange,
  idPrefix,
  readOnly,
  invalidText,
  emptyOption = 'All',
}) => {
  const id = `${idPrefix}-${field.name}`;
  const label = <RequiredLabel text={field.label} required={!!field.required} suffix={field.labelSuffix} />;
  const [codes, setCodes] = useState<CodeOption[] | null>(null);
  const { codeList } = useScreenApi();

  useEffect(() => {
    if (!field.codeList) return;
    let cancelled = false;
    codeList(field.codeList)
      .then((c) => !cancelled && setCodes(c))
      .catch(() => !cancelled && setCodes([]));
    return () => {
      cancelled = true;
    };
  }, [codeList, field.codeList]);

  const common = {
    id,
    labelText: label,
    invalid: !!invalidText,
    invalidText,
    helperText: field.helperText,
    disabled: readOnly,
  };

  // A code list is a dropdown even when the definition doesn't say 'select'.
  switch (field.type ?? (field.codeList ? 'select' : 'text')) {
    case 'date':
      return (
        // Carbon sends Tab from the input into the open calendar, so a typed date took two
        // Tabs to leave the field. Stopping Tab before Carbon's own handler lets the browser
        // move on; flatpickr then takes the typed date as the input loses focus.
        <div className="hbs-date" onKeyDownCapture={tabOutOfDate}>
          {/* Carbon's DatePicker copies its own `invalid` onto the input it wraps,
            so the flag must be set here too or the error never shows. */}
          <DatePicker
            datePickerType="single"
            dateFormat="Y-m-d"
            value={value ? [value] : []}
            invalid={!!invalidText}
            onChange={(dates: Date[]) => onChange(toIsoDate(dates[0]))}
          >
            <DatePickerInput
              id={id}
              labelText={label}
              placeholder="YYYY-MM-DD"
              pattern="\d{4}-\d{2}-\d{2}"
              invalid={!!invalidText}
              invalidText={invalidText}
              disabled={readOnly}
            />
          </DatePicker>
        </div>
      );
    case 'select':
    case 'yesno': {
      const options =
        field.type === 'yesno'
          ? [
              { value: 'Y', label: 'Yes' },
              { value: 'N', label: 'No' },
            ]
          : alphabetical(
              field.options ??
                (codes ?? []).map((c) => ({
                  value: c.code,
                  label: c.label ?? (c.description ? `${c.code} - ${c.description}` : c.code),
                })),
              (o) => o.label,
            );
      // A stored value outside the list (an old sampling year, say) still shows.
      const shown =
        value && field.type !== 'yesno' && !options.some((o) => o.value === value)
          ? [{ value, label: value }, ...options]
          : options;
      return (
        <Select {...common} value={value} onChange={(e) => onChange(e.target.value)}>
          <SelectItem value="" text={field.codeList && codes === null ? 'Loading…' : emptyOption} />
          {shown.map((o) => (
            <SelectItem key={o.value} value={o.value} text={o.label} />
          ))}
        </Select>
      );
    }
    case 'radio':
      return (
        <RadioButtonGroup
          legendText={label}
          helperText={field.helperText}
          name={id}
          valueSelected={value}
          onChange={(v) => onChange(String(v ?? ''))}
          disabled={readOnly}
          orientation="vertical"
        >
          {(field.options ?? []).map((o) => (
            <RadioButton key={o.value} id={`${id}-${o.value}`} labelText={o.label} value={o.value} />
          ))}
        </RadioButtonGroup>
      );
    case 'checkbox':
      return (
        <Checkbox
          id={id}
          labelText={field.label}
          checked={value === 'Y'}
          disabled={readOnly}
          onChange={(_, { checked }) => onChange(checked ? 'Y' : 'N')}
        />
      );
    case 'multiselect': {
      // A drop-down of check boxes, sent as one comma-joined value like 'checkboxes'.
      const options = alphabetical(field.options ?? [], (o) => o.label);
      const ticked = new Set(value ? value.split(',') : []);
      const selected = options.filter((o) => ticked.has(o.value));
      const summary =
        selected.length === 0
          ? 'None selected'
          : selected.length === options.length
            ? 'All'
            : selected.map((o) => o.label).join(', ');
      return (
        <MultiSelect<{ value: string; label: string }>
          id={id}
          titleText={label}
          label={summary}
          items={options}
          itemToString={(o) => o?.label ?? ''}
          selectedItems={selected}
          sortItems={(items) => [...items]}
          selectionFeedback="fixed"
          disabled={readOnly}
          invalid={!!invalidText}
          invalidText={invalidText}
          helperText={field.helperText}
          onChange={({ selectedItems }) => {
            const next = new Set((selectedItems ?? []).map((o) => o.value));
            onChange(options.filter((o) => next.has(o.value)).map((o) => o.value).join(','));
          }}
        />
      );
    }
    case 'checkboxes': {
      // Legacy indexed check boxes (P046 Version Status, P431/P441 Billing Type): any number
      // ticked, sent as one comma-joined value (backend Type.LIST, report CSV prompts).
      const options = field.options ?? [];
      const ticked = new Set(value ? value.split(',') : []);
      const set = (next: Set<string>) =>
        onChange(options.filter((o) => next.has(o.value)).map((o) => o.value).join(','));
      return (
        <fieldset className="cds--fieldset hbs-checkboxes" disabled={readOnly}>
          <legend className="cds--label">{label}</legend>
          <div className="hbs-checkboxes__items">
            {options.map((o) => (
              <Checkbox
                key={o.value}
                id={`${id}-${o.value}`}
                labelText={o.label}
                checked={ticked.has(o.value)}
                onChange={(_, { checked }) => {
                  const next = new Set(ticked);
                  if (checked) next.add(o.value);
                  else next.delete(o.value);
                  set(next);
                }}
              />
            ))}
          </div>
          {options.length > 4 && (
            <div className="hbs-checkboxes__all">
              <Button kind="ghost" size="sm" onClick={() => set(new Set(options.map((o) => o.value)))}>
                Check All
              </Button>
              <Button kind="ghost" size="sm" onClick={() => set(new Set())}>
                Clear All
              </Button>
            </div>
          )}
          {invalidText ? (
            <div className="cds--form-requirement hbs-checkboxes__error">{invalidText}</div>
          ) : field.helperText ? (
            <div className="cds--form__helper-text">{field.helperText}</div>
          ) : null}
        </fieldset>
      );
    }
    case 'textarea':
      return (
        <TextArea
          {...common}
          value={value}
          maxCount={field.maxLength}
          enableCounter={!!field.maxLength}
          onChange={(e) => onChange(e.target.value)}
        />
      );
    case 'client':
      // The standard client lookup (nr-fta's), client only. A client field
      // with a Location partner is rendered as a pair by FieldGrid.
      return (
        <ClientComboBox
          id={id}
          titleText={label}
          clientNumber={value}
          onChange={(next) => onChange(next.clientNumber)}
          location="none"
          helperText={field.helperText}
          invalid={!!invalidText}
          invalidText={invalidText}
          disabled={readOnly}
        />
      );
    case 'number':
      return (
        <TextInput
          {...common}
          inputMode="decimal"
          value={value}
          maxLength={field.maxLength}
          placeholder={field.placeholder}
          onChange={(e) => onChange(e.target.value.replace(/[^\d.-]/g, ''))}
        />
      );
    default:
      return (
        <TextInput
          {...common}
          value={value}
          maxLength={field.maxLength}
          placeholder={field.placeholder}
          onChange={(e) => onChange(field.upper ? e.target.value.toUpperCase() : e.target.value)}
        />
      );
  }
};

export default FieldInput;
