import { definitionSyntax } from 'css-tree'

export function compile({ properties, types, functions }) {
  const unresolved = new Set(), unsupported = new Set(), cycles = new Set()
  const trees = new Map()
  // Only the call name matters for insertion, even when argument syntax varies by scope.
  const functionNames = new Set(Object.values(functions).map(f => f.name))
  const sorted = items => [...new Set(items)].sort()
  const numeric = new Set(['number', 'integer', 'length', 'percentage', 'angle', 'time',
    'frequency', 'resolution', 'flex'])
  function tree(syntax) {
    if (!trees.has(syntax)) trees.set(syntax, definitionSyntax.parse(syntax))
    return trees.get(syntax)
  }

  function first(property) {
    const keywords = [], calls = [], values = [], active = new Set()
    // Return whether the term can be empty, so a sequence only exposes legal starters.
    function visit(node, scope) {
      switch (node.type) {
        case 'Group': {
          const sequence = node.combinator === ' '
          const nullable = []
          for (const term of node.terms) {
            const optional = visit(term, scope)
            if (sequence && !optional) return false
            nullable.push(optional)
          }
          return !node.disallowEmpty && (node.combinator === '|' ? nullable.some(Boolean)
            : node.combinator !== '||' && nullable.every(Boolean))
        }
        case 'Multiplier': return visit(node.term, scope) || node.min === 0
        case 'Keyword': keywords.push(node.name); break
        case 'Function': calls.push(node.name); break
        case 'Property': return resolve(properties[node.name], node.name)
        case 'Type': {
          const name = node.name
          if (name.endsWith('()')) {
            if (functionNames.has(name)) calls.push(name.slice(0, -2))
            else unresolved.add(name)
            break
          }
          const type = types[name + ' for ' + scope] ?? types[name]
          if (numeric.has(name)) values.push(name)
          else if (type?.syntax) return resolve(type, '<' + name + '>')
          else if (!type) unresolved.add('<' + name + '>')
          else unsupported.add('<' + name + '> (prose)')
          break
        }
        default: unsupported.add(node.type)
      }
      return false
    }
    function resolve(feature, scope) {
      if (!feature?.syntax) {
        unresolved.add(scope)
        return false
      }
      if (active.has(feature)) {
        cycles.add(scope)
        return false
      }
      active.add(feature)
      const optional = visit(tree(feature.syntax), scope)
      active.delete(feature)
      return optional
    }
    resolve(property, property.name)
    return {
      keywords: sorted(keywords), functions: sorted(calls), types: sorted(values),
      longhands: sorted(property.longhands ?? []), resetLonghands: sorted(property.resetLonghands ?? [])
    }
  }

  const entries = Object.keys(properties).sort().map(name => [name, first(properties[name])])
  const resolved = entries.filter(([, v]) => v.keywords.length || v.functions.length || v.types.length)
  return {
    properties: Object.fromEntries(entries),
    report: { total: entries.length, withStarters: resolved.length, parsed: trees.size,
      unresolved: sorted(unresolved), unsupported: sorted(unsupported), cycles: sorted(cycles) }
  }
}
