import { Children, cloneElement } from 'react';

export default function FormField({ id, label, error, children }) {
  const control = Children.only(children);
  const fieldId = id || control.props.id;
  const descriptionIds = [control.props['aria-describedby'], error ? `${fieldId}-error` : null]
    .filter(Boolean)
    .join(' ');

  return (
    <div className={`form-field${error ? ' form-field-invalid' : ''}`}>
      <label htmlFor={fieldId}>{label}</label>
      {cloneElement(control, {
        id: fieldId,
        'aria-invalid': error ? 'true' : 'false',
        'aria-describedby': descriptionIds || undefined,
      })}
      {error && <span id={`${fieldId}-error`} className="field-error" role="alert">{error}</span>}
    </div>
  );
}