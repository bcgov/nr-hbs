import { ComboBox, Select, SelectItem, type ComboBoxProps } from '@carbon/react';
import { useEffect, useLayoutEffect, useMemo, useRef, useState, type FC, type ReactNode } from 'react';
import { createPortal } from 'react-dom';

import { clientStatus } from '@/components/StatusTag/clientStatus';
import StatusTag from '@/components/StatusTag/StatusTag';
import { getClientLocations, searchClientsAuto, type ClientSearchResult } from '@/services/clientSearch';

import './ClientComboBox.css';
import { alphabetical } from '@/components/screens/sortOptions';

/** Characters typed before the first request (an all-digit client number goes sooner). */
const MIN_CHARS = 3;

/** Idle time before the request goes out, so a fast typist makes one call, not eight. */
const DEBOUNCE_MS = 350;

/** Locations fetched for the picked client: every one, in practice. */
const LOCATION_PAGE = 100;

type ClientOption = {
  id: string;
  clientNumber: string;
  label: string;
  /** FOREST_CLIENT.CLIENT_STATUS_CODE; absent on a pin rebuilt from a value. */
  statusCode?: string;
};

const optionFrom = (c: ClientSearchResult): ClientOption => ({
  id: c.clientNumber ?? '',
  clientNumber: c.clientNumber ?? '',
  label: `${c.clientNumber ?? ''} — ${c.clientName ?? ''}${c.clientAcronym ? ` (${c.clientAcronym})` : ''}`,
  statusCode: c.clientStatusCode ?? undefined,
});

/** A location as the location field lists it: "00 — NAME, CITY", flagged when expired. */
const locationLabel = (l: ClientSearchResult): string => {
  const place = [l.clientLocnName, l.city].filter((v) => v && v.trim()).join(', ');
  return `${l.clientLocnCode}${place ? ` — ${place}` : ''}${l.locationExpired ? ' (expired)' : ''}`;
};

const isDigits = (s: string) => /^\d+$/.test(s);

/**
 * How the location field behaves:
 * - `optional` (searches, optional form fields): blank means every location;
 * - `required` (forms): a location must be chosen; a client with one location gets it;
 * - `none`: no location field, for a client-only criterion.
 */
export type ClientLocationMode = 'optional' | 'required' | 'none';

/** A suggestion in the open list: its label, then the client's status pill. */
const OptionRow: FC<{ item: ClientOption }> = ({ item }) => {
  const status = clientStatus(item.statusCode);
  return (
    <span className="client-combo__option">
      <span className="client-combo__label">{item.label}</span>
      {status && <StatusTag status={status.label} variant={status.variant} />}
    </span>
  );
};

interface ClientComboBoxProps {
  /** Unique per screen. The location is `${id}-locn`. */
  id: string;
  clientNumber: string;
  clientLocnCode?: string;
  onChange: (next: { clientNumber: string; clientLocnCode: string }) => void;
  titleText?: ReactNode;
  helperText?: string;
  invalid?: boolean;
  invalidText?: string;
  /** Disables both fields. */
  disabled?: boolean;
  /** Disables the location only (e.g. a location that may not change on edit). */
  locationDisabled?: boolean;
  location?: ClientLocationMode;
  locationTitleText?: ReactNode;
  locationHelperText?: string;
  locationInvalidText?: string;
  /** Text of the blank location choice (searches: every location). */
  locationBlankText?: string;
  /** Grid classes for the two cells. */
  clientClassName?: string;
  locationClassName?: string;
}

/**
 * The standard client lookup — nr-fta's ClientComboBox, adapted to HBS's
 * client-number criteria: the client, then its location.
 *
 * - Type a number, acronym or name and pick a suggestion; the location field
 *   then lists only that client's locations. Each suggestion, and the picked
 *   client, carries its status pill.
 * - A typed client number that is not picked still counts (as the legacy
 *   free-text field did); other unpicked text only searches.
 * - A value set from outside (a restored search, a record being edited) is
 *   looked up once, so it reads "number — name" as a pick does.
 *
 * Suggestions come from the Forest Client API through the backend, after
 * {@link MIN_CHARS} characters (any all-digit number sooner) and
 * {@link DEBOUNCE_MS} of quiet.
 */
const ClientComboBox: FC<ClientComboBoxProps> = ({
  id,
  clientNumber,
  clientLocnCode,
  onChange,
  titleText = 'Client',
  helperText = 'Type a client number, acronym or name',
  invalid,
  invalidText,
  disabled,
  locationDisabled,
  location = 'optional',
  locationTitleText = 'Location',
  locationHelperText,
  locationInvalidText,
  locationBlankText = 'All locations',
  clientClassName,
  locationClassName,
}) => {
  const [options, setOptions] = useState<ClientOption[]>([]);
  const [locations, setLocations] = useState<ClientSearchResult[]>([]);
  // The client the loaded locations belong to; the list is stale while it differs.
  const [locationsFor, setLocationsFor] = useState('');
  const [typed, setTyped] = useState('');
  // Bumped to remount Carbon's ComboBox, the only way to change its text from outside.
  const [generation, setGeneration] = useState(0);
  // The picked client's status, kept for when its suggestion list is gone.
  const [picked, setPicked] = useState<{ clientNumber: string; statusCode?: string }>();
  // The full suggestion for a number set from outside rather than picked.
  const [restored, setRestored] = useState<ClientOption>();
  // Guards against an earlier, slower response overwriting a later one.
  const latest = useRef(0);
  // Carbon reports the label it writes into the input after a selection through
  // onInputChange too (for a click, before onChange), so recognising the text
  // as an offered label is what tells an echo from typing.
  const offeredLabels = useMemo(() => new Set(options.map((o) => o.label)), [options]);
  // The number this field last emitted: anything else arrived from outside.
  const emitted = useRef(clientNumber);
  const emit = (next: { clientNumber: string; clientLocnCode: string }) => {
    emitted.current = next.clientNumber;
    onChange(next);
  };

  // A number set from outside (Clear all, a preset, a restored search) remounts
  // the box so its text follows; the user's own typing never does.
  useEffect(() => {
    if (clientNumber !== emitted.current) {
      emitted.current = clientNumber;
      setTyped('');
      setGeneration((g) => g + 1);
    }
  }, [clientNumber]);

  // Enter picks the first suggestion: highlight it whenever a fresh list arrives.
  const actions: ComboBoxProps<ClientOption>['downshiftActions'] = useRef(undefined);
  useEffect(() => {
    if (options.length > 0 && typed.trim()) actions.current?.setHighlightedIndex(0);
  }, [options, typed]);

  useEffect(() => {
    const text = typed.trim();
    if (text.length < MIN_CHARS && !(text && isDigits(text))) {
      setOptions([]);
      return;
    }
    const ticket = ++latest.current;
    const timer = setTimeout(() => {
      searchClientsAuto(text)
        .then((rows) => {
          if (latest.current === ticket) setOptions(rows.filter((r) => r.clientNumber).map(optionFrom));
        })
        .catch(() => {
          // Not worth a toast mid-word; a typed number still works.
          if (latest.current === ticket) setOptions([]);
        });
    }, DEBOUNCE_MS);
    return () => clearTimeout(timer);
  }, [typed]);

  // The client's locations. A newer client wins over a slower, older response.
  const latestLocations = useRef(0);
  useEffect(() => {
    if (!clientNumber || location === 'none' || !isDigits(clientNumber)) return;
    const ticket = ++latestLocations.current;
    getClientLocations(clientNumber, 0, LOCATION_PAGE)
      .then((page) => {
        if (latestLocations.current !== ticket) return;
        setLocations(page.content.filter((l) => l.clientLocnCode));
        setLocationsFor(clientNumber);
      })
      .catch(() => {
        if (latestLocations.current !== ticket) return;
        setLocations([]);
        setLocationsFor(clientNumber);
      });
  }, [clientNumber, location]);

  const loaded = !!clientNumber && locationsFor === clientNumber;
  const clientLocations = useMemo(() => (loaded ? alphabetical(locations, locationLabel) : []), [loaded, locations]);

  // A client with a single location gets it where a location is required, as
  // the legacy lookup filled both fields.
  useEffect(() => {
    if (location === 'required' && loaded && !clientLocnCode && clientLocations.length === 1 && !locationDisabled) {
      emit({ clientNumber, clientLocnCode: clientLocations[0].clientLocnCode ?? '' });
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [location, loaded, clientLocnCode, clientLocations, clientNumber, locationDisabled]);

  // A number typed and not picked stays as typed: no lookup, no pill.
  const typedNumber = isDigits(typed.trim()) && typed.trim() === clientNumber;
  // A number with no suggestion to show it by: look it up once.
  const known =
    !clientNumber ||
    typedNumber ||
    options.some((o) => o.clientNumber === clientNumber) ||
    restored?.clientNumber === clientNumber;
  useEffect(() => {
    if (known || !clientNumber || !isDigits(clientNumber)) return;
    let current = true;
    searchClientsAuto(clientNumber)
      .then((rows) => {
        const match = rows.find((r) => r.clientNumber === clientNumber);
        if (current && match) setRestored(optionFrom(match));
      })
      .catch(() => {
        // The number alone still works.
      });
    return () => {
      current = false;
    };
  }, [known, clientNumber]);

  // Derived from the value, so a screen's "Clear all" or a preset shows without
  // this component tracking it. A typed number is its own label, so the text stays.
  const selectedItem = useMemo(() => {
    if (!clientNumber) return null;
    return (
      (typedNumber ? undefined : options.find((o) => o.clientNumber === clientNumber)) ??
      (!typedNumber && restored?.clientNumber === clientNumber ? restored : undefined) ?? {
        id: clientNumber,
        clientNumber,
        label: clientNumber,
      }
    );
  }, [options, restored, clientNumber, typedNumber]);

  // The client's status pill sits inside the field, beside its clear button.
  const statusCode =
    selectedItem?.statusCode ?? (picked && picked.clientNumber === clientNumber ? picked.statusCode : undefined);
  const status = clientNumber && !typedNumber ? clientStatus(statusCode) : undefined;
  const [field, setField] = useState<Element | null>(null);
  useLayoutEffect(() => {
    setField(document.getElementById(id)?.closest('.cds--list-box') ?? null);
  }, [id, generation]);

  const combo = (
    <ComboBox
      key={generation}
      id={id}
      titleText={titleText}
      placeholder="Client number, acronym or name"
      helperText={helperText}
      invalid={invalid}
      invalidText={invalidText}
      disabled={disabled}
      items={options}
      downshiftActions={actions}
      itemToString={(item) => item?.label ?? ''}
      itemToElement={(item) => <OptionRow item={item} />}
      selectedItem={selectedItem}
      // The server has already matched on number, acronym and name.
      shouldFilterItem={() => true}
      // Keeps a typed number that matches no suggestion.
      allowCustomValue
      onInputChange={(value) => {
        const text = value ?? '';
        if (offeredLabels.has(text) || text === selectedItem?.label) return;
        setTyped(text);
        const t = text.trim();
        // Digits are the number itself; other text only searches. A new client's
        // locations are not the old one's.
        const number = isDigits(t) ? t : '';
        emit({ clientNumber: number, clientLocnCode: number === clientNumber ? (clientLocnCode ?? '') : '' });
      }}
      onChange={({ selectedItem: item }) => {
        if (!item) setTyped('');
        setPicked(item ? { clientNumber: item.clientNumber, statusCode: item.statusCode } : undefined);
        const number = item?.clientNumber ?? '';
        emit({ clientNumber: number, clientLocnCode: number === clientNumber ? (clientLocnCode ?? '') : '' });
      }}
    />
  );
  const pill =
    status && field
      ? createPortal(
          <span className="client-combo__status">
            <StatusTag status={status.label} variant={status.variant} />
          </span>,
          field,
        )
      : null;

  if (location === 'none') {
    return (
      <div className={clientClassName}>
        {combo}
        {pill}
      </div>
    );
  }

  // A preset location (a record being edited, a restored search) shows before,
  // or even without, the list that holds it.
  const current = clientLocnCode ?? '';
  const listed = clientLocations.some((l) => l.clientLocnCode === current);
  const blankText = location === 'optional' ? locationBlankText : clientNumber ? 'Choose a location' : '';

  return (
    <>
      <div className={clientClassName}>
        {combo}
        {pill}
      </div>
      <div className={locationClassName}>
        <Select
          id={`${id}-locn`}
          labelText={locationTitleText}
          helperText={locationHelperText}
          value={current}
          disabled={disabled || locationDisabled || !clientNumber}
          invalid={!!locationInvalidText}
          invalidText={locationInvalidText}
          onChange={(e) => emit({ clientNumber, clientLocnCode: e.target.value })}
        >
          {(location === 'optional' || !current) && <SelectItem value="" text={blankText} />}
          {current && !listed && <SelectItem value={current} text={current} />}
          {clientLocations.map((l) => (
            <SelectItem key={l.clientLocnCode} value={l.clientLocnCode ?? ''} text={locationLabel(l)} />
          ))}
        </Select>
      </div>
    </>
  );
};

export default ClientComboBox;
